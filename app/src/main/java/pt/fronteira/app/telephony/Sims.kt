package pt.fronteira.app.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import java.util.Locale

data class SimCard(
    val subId: Int,
    val slot: Int,
    val name: String,
    val carrier: String,
    val isEsim: Boolean,
) {
    val label: String get() = if (carrier.isNotBlank() && !name.equals(carrier, ignoreCase = true)) "$name · $carrier" else name
}

data class NetworkInfo(val countryIso: String, val operatorNumeric: String, val operatorName: String)

object Sims {

    fun hasPhonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED

    /** SIM ativos (físicos e eSIM). Precisa de READ_PHONE_STATE. */
    fun list(context: Context): List<SimCard> {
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
            }.sortedBy { it.slot }
        } catch (e: SecurityException) {
            emptyList()
        }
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
