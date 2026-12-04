package pt.fronteira.app.geo

import java.util.Locale

/** Países/territórios onde vale o "roam like at home" (UE + Islândia, Noruega, Liechtenstein). */
object Zone {
    val ISO: Set<String> = setOf(
        // UE-27
        "at", "be", "bg", "hr", "cy", "cz", "dk", "ee", "fi", "fr", "de", "gr", "hu", "ie", "it",
        "lv", "lt", "lu", "mt", "nl", "pl", "pt", "ro", "sk", "si", "es", "se",
        // EEE
        "is", "no", "li",
        // Regiões da UE com código próprio
        "ax", "gf", "gp", "mq", "re", "yt", "mf",
        // O Vaticano usa redes italianas
        "va",
    )

    private val PT: Locale = Locale.forLanguageTag("pt-PT")

    fun isInZone(iso: String): Boolean = iso.lowercase(Locale.ROOT) in ISO

    /** Nome do país em português a partir do código ISO (ex.: "ch" -> "Suíça"). */
    fun countryName(iso: String): String {
        if (iso.isBlank()) return "?"
        val n = Locale("", iso.uppercase(Locale.ROOT)).getDisplayCountry(PT)
        return n.ifBlank { iso.uppercase(Locale.ROOT) }
    }

    /** Bandeira emoji a partir de um código ISO de 2 letras. */
    fun flag(code: String?): String {
        val c = code?.uppercase(Locale.ROOT) ?: return "🏳️"
        if (c.length != 2 || !c.all { it in 'A'..'Z' }) return "🏳️"
        val first = Character.toChars(0x1F1E6 + (c[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (c[1] - 'A'))
        return String(first) + String(second)
    }
}
