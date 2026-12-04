package pt.fronteira.app.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import pt.fronteira.app.Prefs
import pt.fronteira.app.data.EsimOffer
import pt.fronteira.app.data.EsimStore
import pt.fronteira.app.monitor.MonitorService
import pt.fronteira.app.monitor.StatusStore
import pt.fronteira.app.telephony.SimCard
import pt.fronteira.app.telephony.Sims
import pt.fronteira.app.update.Updater

data class PermState(
    val location: Boolean = false,
    val background: Boolean = false,
    val notifications: Boolean = false,
    val phone: Boolean = false,
    val battery: Boolean = false,
    val installUpdates: Boolean = false,
) {
    val essentialsOk: Boolean get() = location && notifications && phone
    val allOk: Boolean get() = essentialsOk && background && battery

    companion object {
        private fun granted(c: Context, p: String) =
            ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED

        fun read(c: Context) = PermState(
            location = granted(c, Manifest.permission.ACCESS_FINE_LOCATION),
            background = granted(c, Manifest.permission.ACCESS_BACKGROUND_LOCATION),
            notifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                granted(c, Manifest.permission.POST_NOTIFICATIONS),
            phone = granted(c, Manifest.permission.READ_PHONE_STATE),
            battery = c.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(c.packageName) == true,
            installUpdates = c.packageManager.canRequestPackageInstalls(),
        )
    }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    val status = StatusStore.flow
    val update = Updater.state
    val esims = EsimStore.flow

    enum class Screen { HOME, SETTINGS }

    var screen by mutableStateOf(Screen.HOME)
    /** true quando o app foi aberto pelo botão "Ver eSIMs" do aviso. */
    var highlightEsims by mutableStateOf(false)

    init {
        EsimStore.load(app)
    }

    var enabled by mutableStateOf(prefs.monitoringEnabled)
        private set
    var thresholdKm by mutableFloatStateOf(prefs.thresholdKm)
        private set
    var travelSubId by mutableIntStateOf(prefs.travelSubId)
        private set
    var autoUpdate by mutableStateOf(prefs.autoUpdate)
        private set
    var sims by mutableStateOf<List<SimCard>>(emptyList())
        private set
    var dataSubId by mutableIntStateOf(Sims.defaultDataSubId())
        private set
    var perms by mutableStateOf(PermState())
        private set

    private var checkedUpdateOnce = false

    fun onResume() {
        val ctx = getApplication<Application>()
        perms = PermState.read(ctx)
        sims = Sims.list(ctx)
        dataSubId = Sims.defaultDataSubId()
        // Sem SIM de viagem escolhido e com 2 SIM: sugere o que não está nos dados
        val activeSims = sims.filter { it.active }
        if (travelSubId < 0 && activeSims.size == 2) {
            activeSims.firstOrNull { it.subId != dataSubId }?.let { selectTravelSim(it.subId) }
        }
        if (enabled) {
            if (MonitorService.hasLocationPermission(ctx)) MonitorService.start(ctx) else setMonitoring(false)
        }
        if (!checkedUpdateOnce) {
            checkedUpdateOnce = true
            checkUpdates()
        }
    }

    /** Devolve false se faltar a permissão de localização (o ecrã pede-a). */
    fun setMonitoring(on: Boolean): Boolean {
        val ctx = getApplication<Application>()
        if (on && !MonitorService.hasLocationPermission(ctx)) return false
        enabled = on
        prefs.monitoringEnabled = on
        if (on) MonitorService.start(ctx) else MonitorService.stop(ctx)
        return true
    }

    fun selectTravelSim(subId: Int) {
        travelSubId = subId
        prefs.travelSubId = subId
        MonitorService.refresh(getApplication())
    }

    fun forgetSim(subId: Int) {
        val ctx = getApplication<Application>()
        Sims.forget(ctx, subId)
        if (travelSubId == subId) selectTravelSim(-1)
        sims = Sims.list(ctx)
    }

    fun changeThreshold(km: Float) {
        thresholdKm = km
    }

    fun saveThreshold() {
        prefs.thresholdKm = thresholdKm
        prefs.lastAlertKey = null
        MonitorService.refresh(getApplication())
    }

    fun changeAutoUpdate(on: Boolean) {
        autoUpdate = on
        prefs.autoUpdate = on
    }

    fun saveEsim(offer: EsimOffer) = EsimStore.save(getApplication(), offer)

    fun deleteEsim(id: String) = EsimStore.delete(getApplication(), id)

    fun checkUpdates() {
        viewModelScope.launch { Updater.check() }
    }

    fun installUpdate(release: Updater.Release) {
        viewModelScope.launch { Updater.downloadAndInstall(getApplication(), release) }
    }
}
