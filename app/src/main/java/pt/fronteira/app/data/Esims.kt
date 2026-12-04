package pt.fronteira.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Sugestão de eSIM de viagem guardada pelo utilizador. */
data class EsimOffer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val link: String = "",
    val price: String = "",
    val plan: String = "",      // ex.: "10 GB · 30 dias"
    val coverage: String = "",  // ex.: "Suíça, Reino Unido"
    val notes: String = "",
) {
    /** Link pronto a abrir no navegador (acrescenta https:// se faltar). */
    val url: String?
        get() {
            val l = link.trim()
            if (l.isEmpty()) return null
            return if (l.startsWith("http://", true) || l.startsWith("https://", true)) l else "https://$l"
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("link", link); put("price", price)
        put("plan", plan); put("coverage", coverage); put("notes", notes)
    }

    companion object {
        fun fromJson(j: JSONObject) = EsimOffer(
            id = j.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = j.optString("name"),
            link = j.optString("link"),
            price = j.optString("price"),
            plan = j.optString("plan"),
            coverage = j.optString("coverage"),
            notes = j.optString("notes"),
        )
    }
}

/** Lista de eSIMs guardada em SharedPreferences (JSON), partilhada entre ecrã e notificações. */
object EsimStore {
    private const val FILE = "fronteira"
    private const val KEY = "esims"

    private val _flow = MutableStateFlow<List<EsimOffer>>(emptyList())
    val flow: StateFlow<List<EsimOffer>> = _flow
    @Volatile private var loaded = false

    fun list(context: Context): List<EsimOffer> {
        if (!loaded) load(context)
        return _flow.value
    }

    fun load(context: Context) {
        val raw = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
        _flow.value = try {
            val arr = JSONArray(raw ?: "[]")
            (0 until arr.length()).map { EsimOffer.fromJson(arr.getJSONObject(it)) }.filter { it.name.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
        loaded = true
    }

    fun save(context: Context, offer: EsimOffer) {
        val current = list(context)
        val updated = if (current.any { it.id == offer.id }) current.map { if (it.id == offer.id) offer else it }
        else current + offer
        persist(context, updated)
    }

    fun delete(context: Context, id: String) = persist(context, list(context).filterNot { it.id == id })

    private fun persist(context: Context, items: List<EsimOffer>) {
        val arr = JSONArray().apply { items.forEach { put(it.toJson()) } }
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putString(KEY, arr.toString()).apply()
        _flow.value = items
    }
}
