package pt.fronteira.app.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class SimCard(
    val subId: Int,
    val slot: Int,
    val name: String,
    val carrier: String,
    val isEsim: Boolean,
    /** false = chip/eSIM desligado agora (vem da memória do app). */
    val active: Boolean = true,
) {
    val label: String get() = if (carrier.isNotBlank() && !name.equals(carrier, ignoreCase = true)) "$name · $carrier" else name

    fun toJson(): JSONObject = JSONObject().apply {
        put("subId", subId); put("slot", slot); put("name", name); put("carrier", carrier); put("esim", isEsim)
    }

    companion object {
        fun fromJson(j: JSONObject) = SimCard(
            subId = j.getInt("subId"),
            slot = j.optInt("slot", -1),
            name = j.optString("name"),
            carrier = j.optString("carrier"),
            isEsim = j.optBoolean("esim"),
            active = false,
        )
    }
}

data class NetworkInfo(val countryIso: String, val operatorNumeric: String, val operatorName: String)

object Sims {
    private const val FILE = "fronteira"
    private const val KEY_KNOWN = "known_sims"

    fun hasPhonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    /** Só os chips ligados neste momento (é tudo o que o Android mostra a apps normais). */
    fun active(context: Context): List<SimCard> {
        if (!hasPhonePermission(context)) return emptyList()
        val sm = context.getSystemService(SubscriptionManager::class.java) ?: return emptyList()
        return try {
            sm.activeSubscriptionInfoList.orEmpty().map { info ->
                SimCard(
                    subId = info.subscriptionId,
                    slot = info.simSlotIndex,
                    name = info.displayName?.toString()?.takeIf { it.isNotBlank() } ?: "SIM ${info.simSlotIndex + 1}",
                    carrier = info.carrierName?.toString().orEmpty(),
                    isEsim = info.isEmbedded,
                )
            }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    /**
     * Chips ligados + chips/eSIMs que o app já viu ligados e que agora estão desligados.
     * O Android esconde as eSIMs desligadas, por isso o app guarda-as na memória quando as vê.
     */
    fun list(context: Context): List<SimCard> {
        val active = active(context)
        val known = loadKnown(context).toMutableMap()
        var changed = false
        for (sim in active) {
            val prev = known[sim.subId]
            val stored = sim.copy(active = false)
            if (prev != stored) {
                known[sim.subId] = stored
                changed = true
            }
        }
        if (changed) saveKnown(context, known.values)
        val activeIds = active.map { it.subId }.toSet()
        val inactive = known.values.filter { it.subId !in activeIds }
        return (active.sortedBy { it.slot } + inactive.sortedBy { it.name })
    }

    /** Apaga da memória um chip desligado que já não existe. */
    fun forget(context: Context, subId: Int) {
        saveKnown(context, loadKnown(context).values.filter { it.subId != subId })
    }

    private fun loadKnown(context: Context): Map<Int, SimCard> {
        val raw = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_KNOWN, null)
            ?: return emptyMap()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { SimCard.fromJson(arr.getJSONObject(it)) }.associateBy { it.subId }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun saveKnown(context: Context, sims: Collection<SimCard>) {
        val arr = JSONArray().apply { sims.forEach { put(it.toJson()) } }
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY_KNOWN, arr.toString()).apply()
    }

    /** SIM que está a ser usado para dados móveis neste momento. */
    fun defaultDataSubId(): Int = SubscriptionManager.getDefaultDataSubscriptionId()

    /** Rede onde o SIM de dados está ligado (país e operador). Não precisa de permissões. */
    fun network(context: Context, subId: Int = defaultDataSubId()): NetworkInfo {
        val base = context.getSystemService(TelephonyManager::class.java)
            ?: return NetworkInfo("", "", "")
        val tm = if (SubscriptionManager.isValidSubscriptionId(subId)) base.createForSubscriptionId(subId) else base
        return try {
            NetworkInfo(
                countryIso = tm.networkCountryIso.orEmpty().lowercase(Locale.ROOT),
                operatorNumeric = tm.networkOperator.orEmpty(),
                operatorName = tm.networkOperatorName.orEmpty(),
            )
        } catch (e: SecurityException) {
            NetworkInfo("", "", "")
        }
    }
}
