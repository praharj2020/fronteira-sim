package pt.fronteira.app.monitor

import pt.fronteira.app.geo.BorderIndex
import pt.fronteira.app.geo.Zone

/** Regras puras (sem Android) que decidem o estado a partir da posição e da rede. */
object AlertEngine {

    fun classify(
        nearest: BorderIndex.Nearest?,
        networkIso: String,
        operatorNumeric: String,
        thresholdKm: Double,
    ): Pair<ZoneState, Reason> {
        val netKnown = networkIso.isNotBlank()
        val netInZone = netKnown && Zone.isInZone(networkIso)
        return when {
            operatorNumeric.startsWith("901") -> ZoneState.OUTSIDE to Reason.MARITIME
            netKnown && !netInZone -> ZoneState.OUTSIDE to Reason.FOREIGN_NETWORK
            nearest?.inside == true && netInZone -> ZoneState.APPROACHING to Reason.GEO_INSIDE_ZONE_NET
            nearest?.inside == true -> ZoneState.OUTSIDE to Reason.GEO_INSIDE
            nearest != null && nearest.distanceKm <= thresholdKm -> ZoneState.APPROACHING to Reason.GEO_NEAR
            nearest == null && !netKnown -> ZoneState.UNKNOWN to Reason.NONE
            else -> ZoneState.SAFE to Reason.NONE
        }
    }

    sealed interface Action {
        data object None : Action
        data class Alert(val key: String) : Action
        data object CancelAlert : Action
        data object SuggestReturn : Action
    }

    /**
     * Decide que notificação mostrar.
     * @param onTravelSim true se os dados já estão no SIM de viagem escolhido.
     */
    fun decide(
        status: MonitorStatus,
        onTravelSim: Boolean,
        now: Long,
        snoozeUntil: Long,
        lastAlertKey: String?,
        lastAlertAt: Long,
        returnPending: Boolean,
    ): Action {
        val risky = status.state == ZoneState.APPROACHING || status.state == ZoneState.OUTSIDE
        if (risky) {
            if (onTravelSim) return Action.CancelAlert
            if (now < snoozeUntil) return Action.None
            val key = "${status.state}:${status.reason}:${status.countryCode ?: status.networkIso}"
            val repeatMs = if (status.state == ZoneState.OUTSIDE) 30 * 60_000L else Long.MAX_VALUE
            return if (key != lastAlertKey || now - lastAlertAt > repeatMs) Action.Alert(key) else Action.None
        }
        if (status.state == ZoneState.SAFE) {
            return if (returnPending && onTravelSim) Action.SuggestReturn else Action.CancelAlert
        }
        return Action.None
    }
}
