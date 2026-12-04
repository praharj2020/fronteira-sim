package pt.fronteira.app.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import pt.fronteira.app.Prefs
import pt.fronteira.app.update.UpdateWorker

/** Arranca a vigilância depois de ligar o telefone e depois de cada auto-atualização. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                if (Prefs(context).monitoringEnabled) MonitorService.start(context)
                UpdateWorker.schedule(context)
            }
        }
    }
}

/** Botão "Adiar 1 h" do aviso. */
class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_SNOOZE) {
            Prefs(context).snoozeUntil = System.currentTimeMillis() + 60 * 60_000L
            Notifications.cancelAlert(context)
        }
    }

    companion object {
        const val ACTION_SNOOZE = "pt.fronteira.app.SNOOZE"
    }
}
