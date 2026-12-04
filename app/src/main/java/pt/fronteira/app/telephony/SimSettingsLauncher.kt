package pt.fronteira.app.telephony

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings

/**
 * O Android não deixa apps normais trocarem o SIM de dados.
 * Isto abre o ecrã do sistema mais direto disponível, por ordem de preferência.
 */
object SimSettingsLauncher {

    private fun candidates(): List<Intent> = listOf(
        // Samsung One UI: "Gestor de cartões SIM"
        Intent().setClassName(
            "com.samsung.android.app.telephonyui",
            "com.samsung.android.app.telephonyui.netsettings.ui.simcardmanager.SimCardMgrActivity",
        ),
        // Android 12+: "SIMs"
        Intent("android.settings.MANAGE_ALL_SIM_PROFILES_SETTINGS"),
        // Painel rápido de Internet (Android 10+)
        Intent("android.settings.panel.action.INTERNET_CONNECTIVITY"),
        Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
    )

    /** Devolve true se conseguiu abrir algum ecrã. */
    fun open(activity: Activity): Boolean {
        for (intent in candidates()) {
            try {
                activity.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }
        return false
    }
}
