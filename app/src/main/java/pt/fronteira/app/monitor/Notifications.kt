package pt.fronteira.app.monitor

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import pt.fronteira.app.R
import pt.fronteira.app.data.EsimStore
import pt.fronteira.app.geo.Zone
import pt.fronteira.app.telephony.SimCard
import pt.fronteira.app.ui.MainActivity
import pt.fronteira.app.ui.SimSwitchActivity
import java.util.Locale

object Notifications {
    const val CH_MONITOR = "monitor"
    const val CH_ALERTS = "alerts"
    const val CH_UPDATES = "updates"

    const val ID_ONGOING = 1
    const val ID_ALERT = 2
    const val ID_RETURN = 3
    const val ID_UPDATE = 4

    private val PT = Locale.forLanguageTag("pt-PT")

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_MONITOR, "Vigilância em segundo plano", NotificationManager.IMPORTANCE_MIN).apply {
                description = "Notificação silenciosa obrigatória enquanto o app vigia a localização."
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERTS, "Avisos de fronteira", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Aviso quando se aproxima de um país fora da zona de roaming."
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_UPDATES, "Atualizações do app", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    private fun canPost(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    const val EXTRA_SHOW_ESIMS = "pt.fronteira.app.SHOW_ESIMS"

    private fun openEsimsIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 3,
        Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_SHOW_ESIMS, true)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun switchSimIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 1,
        Intent(context, SimSwitchActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun km(d: Double): String =
        if (d >= 100) String.format(PT, "%.0f km", d) else String.format(PT, "%.1f km", d)

    fun summary(s: MonitorStatus?): String {
        if (s == null) return "À espera da primeira localização…"
        val place = s.countryName?.let { "${Zone.flag(s.countryCode)} $it" }
        return when (s.state) {
            ZoneState.SAFE -> if (place != null && s.distanceKm != null) "Tranquilo · $place a ${km(s.distanceKm)}" else "Tranquilo"
            ZoneState.APPROACHING -> if (s.reason == Reason.GEO_INSIDE_ZONE_NET) "Em $place (ainda em rede da UE)"
            else "Perto: $place a ${km(s.distanceKm ?: 0.0)}"
            ZoneState.OUTSIDE -> when (s.reason) {
                Reason.MARITIME -> "Rede marítima/avião"
                Reason.FOREIGN_NETWORK -> "Rede estrangeira: ${Zone.flag(s.networkIso)} ${Zone.countryName(s.networkIso)}"
                else -> "Fora da zona: $place"
            }
            ZoneState.UNKNOWN -> "Sem localização nem rede"
        }
    }

    fun ongoing(context: Context, status: MonitorStatus?): Notification =
        NotificationCompat.Builder(context, CH_MONITOR)
            .setSmallIcon(R.drawable.ic_stat_border)
            .setContentTitle("Fronteira ativa")
            .setContentText(summary(status))
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
            .setContentIntent(openAppIntent(context))
            .build()

    @SuppressLint("MissingPermission")
    fun updateOngoing(context: Context, status: MonitorStatus?) {
        if (!canPost(context)) return
        NotificationManagerCompat.from(context).notify(ID_ONGOING, ongoing(context, status))
    }

    @SuppressLint("MissingPermission")
    fun alert(context: Context, s: MonitorStatus, travel: SimCard?) {
        if (!canPost(context)) return
        val place = "${Zone.flag(s.countryCode)} ${s.countryName ?: ""}".trim()
        val title = when (s.reason) {
            Reason.GEO_NEAR -> "$place a ${km(s.distanceKm ?: 0.0)}"
            Reason.GEO_INSIDE_ZONE_NET -> "Está em $place"
            Reason.GEO_INSIDE -> "Está em $place — fora da zona de roaming"
            Reason.FOREIGN_NETWORK -> "Ligado a rede de ${Zone.flag(s.networkIso)} ${Zone.countryName(s.networkIso)}"
            Reason.MARITIME -> "Ligado a rede marítima/avião"
            Reason.NONE -> "Atenção ao roaming"
        }
        val what = when (s.reason) {
            Reason.GEO_NEAR -> "Está perto de um país fora da zona de roaming da UE."
            Reason.GEO_INSIDE_ZONE_NET -> "Ainda está numa rede da UE, mas o telefone pode mudar para a rede local a qualquer momento."
            Reason.MARITIME -> "As redes de barcos e aviões cobram tarifas muito altas."
            else -> "Os dados móveis deste SIM vão ser cobrados como roaming."
        }
        val todo = when {
            travel == null -> "Desligue os dados móveis do SIM atual ou escolha um SIM de viagem no app."
            !travel.active -> "Ligue ${if (travel.isEsim) "a eSIM" else "o chip"} «${travel.label}» no Gerenciador de chip e escolha-${if (travel.isEsim) "a" else "o"} em «Dados móveis»."
            else -> "Mude os dados móveis para «${travel.label}»."
        }
        val text = "$what $todo"

        val snooze = PendingIntent.getBroadcast(
            context, 2,
            Intent(context, AlertActionReceiver::class.java).setAction(AlertActionReceiver.ACTION_SNOOZE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val esims = EsimStore.list(context)
        val fullText = if (esims.isEmpty()) text
        else "$text\n\neSIMs guardados: " + esims.take(3).joinToString(", ") { e ->
            if (e.price.isNotBlank()) "${e.name} (${e.price})" else e.name
        }
        val builder = NotificationCompat.Builder(context, CH_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_border)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(switchSimIntent(context))
            .addAction(0, if (travel != null) "Trocar SIM de dados" else "Abrir gestão de SIM", switchSimIntent(context))
        if (esims.isNotEmpty()) builder.addAction(0, "Ver eSIMs", openEsimsIntent(context))
        val n = builder
            .addAction(0, "Adiar 1 h", snooze)
            .setAutoCancel(false)
            .build()
        NotificationManagerCompat.from(context).notify(ID_ALERT, n)
    }

    @SuppressLint("MissingPermission")
    fun suggestReturn(context: Context) {
        if (!canPost(context)) return
        val text = "Voltou à zona de roaming da UE. Pode voltar a usar o SIM principal para dados."
        val n = NotificationCompat.Builder(context, CH_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_border)
            .setColor(ContextCompat.getColor(context, R.color.brand))
            .setContentTitle("De volta à zona 🇪🇺")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(switchSimIntent(context))
            .addAction(0, "Trocar SIM de dados", switchSimIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID_RETURN, n)
    }

    fun cancelAlert(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_ALERT)
    }

    @SuppressLint("MissingPermission")
    fun update(context: Context, title: String, text: String, intent: PendingIntent? = null) {
        if (!canPost(context)) return
        val n = NotificationCompat.Builder(context, CH_UPDATES)
            .setSmallIcon(R.drawable.ic_stat_border)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(intent ?: openAppIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID_UPDATE, n)
    }
}
