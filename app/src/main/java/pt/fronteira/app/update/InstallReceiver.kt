package pt.fronteira.app.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import pt.fronteira.app.AppVisibility
import pt.fronteira.app.monitor.Notifications

/** Recebe o resultado da instalação da atualização. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java) ?: return
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                Updater.setState(Updater.State.WaitingUser)
                var shown = false
                if (AppVisibility.visible) {
                    shown = try {
                        context.startActivity(confirm); true
                    } catch (e: Exception) {
                        false
                    }
                }
                if (!shown) {
                    val pi = PendingIntent.getActivity(
                        context, 10, confirm,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                    Notifications.update(context, "Atualização pronta", "Toque para instalar a nova versão do Fronteira.", pi)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.setState(Updater.State.Idle)
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Updater.setState(Updater.State.Error("Instalação falhou: ${msg ?: "código $status"}"))
            }
        }
    }
}
