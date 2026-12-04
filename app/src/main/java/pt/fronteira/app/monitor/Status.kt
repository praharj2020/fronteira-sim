package pt.fronteira.app.monitor

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import pt.fronteira.app.Prefs

enum class ZoneState { SAFE, APPROACHING, OUTSIDE, UNKNOWN }

enum class Reason {
    NONE,
    GEO_NEAR,          // perto de um país fora da zona
    GEO_INSIDE_ZONE_NET, // já dentro desse país, mas ainda ligado a rede da zona
    GEO_INSIDE,        // dentro de um país fora da zona
    FOREIGN_NETWORK,   // ligado a operador de fora da zona
    MARITIME,          // rede de barco/avião (MCC 901) — muito cara
}

data class MonitorStatus(
    val state: ZoneState,
    val reason: Reason,
    val countryCode: String?,
    val countryName: String?,
    val distanceKm: Double?,
    val networkIso: String,
    val operatorName: String,
    val dataSubId: Int,
    val hasLocation: Boolean,
    val updatedAt: Long,
) {
    fun toJson(): String = JSONObject().apply {
        put("state", state.name); put("reason", reason.name)
        put("code", countryCode ?: ""); put("name", countryName ?: "")
        put("dist", distanceKm ?: -1.0)
        put("netIso", networkIso); put("op", operatorName)
        put("sub", dataSubId); put("loc", hasLocation); put("at", updatedAt)
    }.toString()

    companion object {
        fun fromJson(s: String): MonitorStatus? = try {
            val j = JSONObject(s)
            MonitorStatus(
                state = ZoneState.valueOf(j.getString("state")),
                reason = Reason.valueOf(j.getString("reason")),
                countryCode = j.getString("code").ifBlank { null },
                countryName = j.getString("name").ifBlank { null },
                distanceKm = j.getDouble("dist").takeIf { it >= 0 },
                networkIso = j.getString("netIso"),
                operatorName = j.getString("op"),
                dataSubId = j.getInt("sub"),
                hasLocation = j.getBoolean("loc"),
                updatedAt = j.getLong("at"),
            )
        } catch (e: Exception) {
            null
        }
    }
}

/** Último estado calculado, partilhado entre o serviço e o ecrã. */
object StatusStore {
    private val _flow = MutableStateFlow<MonitorStatus?>(null)
    val flow: StateFlow<MonitorStatus?> = _flow

    fun load(context: Context) {
        if (_flow.value == null) {
            _flow.value = Prefs(context).statusJson?.let { MonitorStatus.fromJson(it) }
        }
    }

    fun update(context: Context, status: MonitorStatus) {
        _flow.value = status
        Prefs(context).statusJson = status.toJson()
    }
}
