package pt.fronteira.app.monitor

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.telephony.ServiceState
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import pt.fronteira.app.Prefs
import pt.fronteira.app.geo.BorderIndex
import pt.fronteira.app.telephony.Sims
import java.util.concurrent.Executors

/**
 * Serviço em primeiro plano (notificação mínima e silenciosa) que vigia a localização.
 * A frequência do GPS adapta-se à distância da fronteira para gastar o mínimo de bateria.
 */
class MonitorService : Service() {

    private enum class Tier(val intervalMs: Long, val priority: Int) {
        FAR(15 * 60_000L, Priority.PRIORITY_BALANCED_POWER_ACCURACY),   // > 150 km
        MID(5 * 60_000L, Priority.PRIORITY_BALANCED_POWER_ACCURACY),    // 50–150 km
        NEAR(2 * 60_000L, Priority.PRIORITY_HIGH_ACCURACY),             // 15–50 km
        CLOSE(45_000L, Priority.PRIORITY_HIGH_ACCURACY),                // < 15 km
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
    private lateinit var fused: FusedLocationProviderClient
    private lateinit var prefs: Prefs
    @Volatile private var tier: Tier? = null
    @Volatile private var lastLocation: Location? = null
    private var telephonyCallback: Any? = null
    private var subsListener: SubscriptionManager.OnSubscriptionsChangedListener? = null

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { loc ->
                lastLocation = loc
                scope.launch { evaluate(loc) }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        fused = LocationServices.getFusedLocationProviderClient(this)
        StatusStore.load(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            ServiceCompat.startForeground(
                this,
                Notifications.ID_ONGOING,
                Notifications.ongoing(this, StatusStore.flow.value),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (e: Exception) {
            // Sem permissão de localização ou arranque em segundo plano bloqueado
            stopSelf()
            return START_NOT_STICKY
        }

        if (!prefs.monitoringEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (tier == null) {
            requestUpdates(Tier.MID)
            registerTelephony()
            registerSubscriptions()
        }
        refreshNow()
        return START_STICKY
    }

    private fun refreshNow() {
        if (!hasLocationPermission(this)) return
        try {
            fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    val l = loc ?: lastLocation
                    if (loc != null) lastLocation = loc
                    scope.launch { evaluate(l) }
                }
                .addOnFailureListener { scope.launch { evaluate(lastLocation) } }
        } catch (e: SecurityException) {
            scope.launch { evaluate(lastLocation) }
        }
    }

    private fun requestUpdates(newTier: Tier) {
        if (!hasLocationPermission(this)) return
        val request = LocationRequest.Builder(newTier.priority, newTier.intervalMs)
            .setMinUpdateIntervalMillis(newTier.intervalMs / 2)
            .setMaxUpdateDelayMillis(newTier.intervalMs)
            .build()
        try {
            fused.removeLocationUpdates(locationCallback)
            fused.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
            tier = newTier
        } catch (e: SecurityException) {
            stopSelf()
        }
    }

    /** Coração do app: calcula o estado, atualiza o ecrã e decide os avisos. */
    private fun evaluate(location: Location?) {
        val index = BorderIndex.get(this)
        val nearest = location?.let { index.nearest(it.latitude, it.longitude) }
        val dataSub = Sims.defaultDataSubId()
        val net = Sims.network(this, dataSub)
        val threshold = prefs.thresholdKm.toDouble()
        val (state, reason) = AlertEngine.classify(nearest, net.countryIso, net.operatorNumeric, threshold)

        val status = MonitorStatus(
            state = state,
            reason = reason,
            countryCode = nearest?.code,
            countryName = nearest?.name,
            distanceKm = nearest?.distanceKm,
            networkIso = net.countryIso,
            operatorName = net.operatorName,
            dataSubId = dataSub,
            hasLocation = location != null,
            updatedAt = System.currentTimeMillis(),
        )
        StatusStore.update(this, status)
        Notifications.updateOngoing(this, status)

        var travelSub = prefs.travelSubId
        val sims = Sims.list(this)
        val travelSim = sims.firstOrNull { it.subId == travelSub }
        val dataSim = sims.firstOrNull { it.subId == dataSub }
        // Se uma eSIM voltar com outro ID, reconhece-a pelo nome
        if (travelSub >= 0 && dataSub != travelSub && travelSim != null && dataSim != null &&
            travelSim.isEsim == dataSim.isEsim && travelSim.name == dataSim.name
        ) {
            travelSub = dataSub
            prefs.travelSubId = dataSub
        }
        val onTravelSim = travelSub >= 0 && dataSub == travelSub
        val action = AlertEngine.decide(
            status = status,
            onTravelSim = onTravelSim,
            now = System.currentTimeMillis(),
            snoozeUntil = prefs.snoozeUntil,
            lastAlertKey = prefs.lastAlertKey,
            lastAlertAt = prefs.lastAlertAt,
            returnPending = prefs.returnPending,
        )
        when (action) {
            is AlertEngine.Action.Alert -> {
                val travel = sims.firstOrNull { it.subId == travelSub }
                Notifications.alert(this, status, travel)
                prefs.lastAlertKey = action.key
                prefs.lastAlertAt = System.currentTimeMillis()
                prefs.returnPending = true
            }
            AlertEngine.Action.CancelAlert -> {
                Notifications.cancelAlert(this)
                if (state == ZoneState.SAFE) {
                    prefs.returnPending = false
                    prefs.lastAlertKey = null
                } else {
                    prefs.returnPending = true // já no SIM de viagem
                }
            }
            AlertEngine.Action.SuggestReturn -> {
                Notifications.cancelAlert(this)
                Notifications.suggestReturn(this)
                prefs.returnPending = false
                prefs.lastAlertKey = null
            }
            AlertEngine.Action.None -> Unit
        }

        // Ajusta a frequência do GPS à distância
        if (location != null) {
            val d = nearest?.distanceKm ?: Double.MAX_VALUE
            val wanted = when {
                state == ZoneState.OUTSIDE -> Tier.MID
                d < threshold + 10 -> Tier.CLOSE
                d < 50 -> Tier.NEAR
                d < 150 -> Tier.MID
                else -> Tier.FAR
            }
            if (wanted != tier) {
                ContextCompat.getMainExecutor(this).execute { requestUpdates(wanted) }
            }
        }
    }

    /** Reage logo que o telefone muda de rede (ex.: apanha uma antena estrangeira). */
    private fun registerTelephony() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        if (!Sims.hasPhonePermission(this)) return
        try {
            val tm = getSystemService(TelephonyManager::class.java) ?: return
            val cb = NetworkCallback()
            tm.registerTelephonyCallback(ContextCompat.getMainExecutor(this), cb)
            telephonyCallback = cb
        } catch (e: Exception) {
            telephonyCallback = null
        }
    }

    /** Sempre que um chip/eSIM é ligado ou desligado: memoriza-o e reavalia. */
    private fun registerSubscriptions() {
        if (subsListener != null || !Sims.hasPhonePermission(this)) return
        val sm = getSystemService(SubscriptionManager::class.java) ?: return
        val listener = object : SubscriptionManager.OnSubscriptionsChangedListener() {
            override fun onSubscriptionsChanged() {
                scope.launch {
                    Sims.list(this@MonitorService)
                    evaluate(lastLocation)
                }
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                sm.addOnSubscriptionsChangedListener(ContextCompat.getMainExecutor(this), listener)
            } else {
                @Suppress("DEPRECATION")
                sm.addOnSubscriptionsChangedListener(listener)
            }
            subsListener = listener
        } catch (e: Exception) {
            subsListener = null
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private inner class NetworkCallback : TelephonyCallback(), TelephonyCallback.ServiceStateListener {
        override fun onServiceStateChanged(serviceState: ServiceState) {
            scope.launch { evaluate(lastLocation) }
        }
    }

    override fun onDestroy() {
        try {
            fused.removeLocationUpdates(locationCallback)
        } catch (_: Exception) {
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (telephonyCallback as? TelephonyCallback)?.let { cb ->
                try {
                    getSystemService(TelephonyManager::class.java)?.unregisterTelephonyCallback(cb)
                } catch (_: Exception) {
                }
            }
        }
        subsListener?.let { l ->
            try {
                getSystemService(SubscriptionManager::class.java)?.removeOnSubscriptionsChangedListener(l)
            } catch (_: Exception) {
            }
        }
        subsListener = null
        scope.cancel()
        executor.shutdown()
        tier = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_REFRESH = "pt.fronteira.app.REFRESH"

        fun hasLocationPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        fun start(context: Context) {
            if (!hasLocationPermission(context)) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
            } catch (_: Exception) {
            }
        }

        fun refresh(context: Context) {
            if (!Prefs(context).monitoringEnabled) return
            if (!hasLocationPermission(context)) return
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, MonitorService::class.java).setAction(ACTION_REFRESH),
                )
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorService::class.java))
        }
    }
}
