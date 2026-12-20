package com.iptv.app.voice

/**
 * Semelhança entre o nome falado e o do catálogo. Nomes de provedor trazem
 * prefixo de país e selo de qualidade ("BR: Globo SP FHD"), que ninguém fala.
 */
object NameMatcher {
    const val IDENTICAL = 4
    const val EXACT = 3
    const val PREFIX = 2
    const val PARTIAL = 1
    const val NONE = 0

    private val NOISE = setOf("hd", "fhd", "sd", "uhd", "4k", "h265", "h264", "hevc", "br", "canais")

    class Query(raw: String) {
        internal val variants: List<String> = VoiceCommandParser.normalize(raw).let { base ->
            listOf(base, VoiceCommandParser.digitsForWords(base)).distinct()
        }
    }

    fun score(query: Query, name: String): Int {
        val full = VoiceCommandParser.normalize(name)
        val clean = core(full)
        return query.variants.maxOf { scoreOne(it, full, clean) }
    }

    private fun core(text: String): String =
        text.split(' ').filter { it !in NOISE }.joinToString(" ").ifBlank { text }

    /** Sem espaços nem letra dobrada: "sport tv" = "SporTV". */
    private fun tight(text: String): String =
        text.replace(" ", "").replace(Regex("([a-z])\\1"), "$1")

    /** "espn 2" não é o começo de "ESPN 21". */
    private fun cutsNumber(query: String, name: String): Boolean =
        query.last().isDigit() && name.getOrNull(query.length)?.isDigit() == true

    private fun scoreOne(query: String, full: String, clean: String): Int {
        if (query.isBlank()) return NONE
        if (query == full) return IDENTICAL
        val q = core(query)
        val tightQ = tight(q)
        val tightName = tight(clean)
        val words = clean.split(' ')
        return when {
            tightQ == tightName -> EXACT
            // "esporte" e "esportes" são a mesma categoria.
            tightQ.length > 3 && tightQ.removeSuffix("s") == tightName.removeSuffix("s") -> EXACT
            clean.startsWith("$q ") ||
                (tightQ.length >= 4 && tightName.startsWith(tightQ) && !cutsNumber(tightQ, tightName)) -> PREFIX
            q.split(' ').all { t ->
                val stem = if (t.length > 4) t.removeSuffix("s") else t
                words.any { w -> if (stem.length >= 3) w.startsWith(stem) else w == stem }
            } -> PARTIAL
            tightQ.length >= 5 && !tightQ.last().isDigit() && tightName.contains(tightQ) -> PARTIAL
            else -> NONE
        }
    }
}
