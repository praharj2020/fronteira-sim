package pt.fronteira.app

import android.content.Context
import android.telephony.SubscriptionManager
import androidx.core.content.edit

/** Definições do utilizador e pequeno estado interno, guardados em SharedPreferences. */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("fronteira", Context.MODE_PRIVATE)

    var monitoringEnabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit { putBoolean("enabled", v) }

    /** Distância (km) a que o aviso dispara. */
    var thresholdKm: Float
        get() = sp.getFloat("threshold_km", 5f)
        set(v) = sp.edit { putFloat("threshold_km", v) }

    /** subscriptionId do SIM a usar fora da zona de roaming. */
    var travelSubId: Int
        get() = sp.getInt("travel_sub", SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        set(v) = sp.edit { putInt("travel_sub", v) }

    var autoUpdate: Boolean
        get() = sp.getBoolean("auto_update", true)
        set(v) = sp.edit { putBoolean("auto_update", v) }

    var snoozeUntil: Long
        get() = sp.getLong("snooze_until", 0L)
        set(v) = sp.edit { putLong("snooze_until", v) }

    var lastAlertKey: String?
        get() = sp.getString("last_alert_key", null)
        set(v) = sp.edit { putString("last_alert_key", v) }

    var lastAlertAt: Long
        get() = sp.getLong("last_alert_at", 0L)
        set(v) = sp.edit { putLong("last_alert_at", v) }

    /** Fica true depois de um aviso; serve para sugerir voltar ao SIM principal no regresso. */
    var returnPending: Boolean
        get() = sp.getBoolean("return_pending", false)
        set(v) = sp.edit { putBoolean("return_pending", v) }

    var statusJson: String?
        get() = sp.getString("status_json", null)
        set(v) = sp.edit { putString("status_json", v) }
}
