package com.iptv.app.voice

import com.iptv.app.domain.model.ContentType
import java.text.Normalizer

/** O que o usuário pediu, já sem as variações de fala (#52). */
sealed interface VoiceCommand {
    data object NextChannel : VoiceCommand
    data object PreviousChannel : VoiceCommand
    data object Play : VoiceCommand
    data object Pause : VoiceCommand
    data object Mute : VoiceCommand
    data object Unmute : VoiceCommand
    data object Tracks : VoiceCommand

    /** Número mostrado na lista de canais. */
    data class ChannelNumber(val number: Int) : VoiceCommand

    /** Aba do app ("home", "live", "movies"…, as chaves do HomeScreen). */
    data class Section(val tab: String) : VoiceCommand

    /** [orOpen]: "mostrar X" também pode ser o nome de um canal. */
    data class Category(
        val name: String,
        val type: ContentType? = null,
        val orOpen: Boolean = false
    ) : VoiceCommand

    data class Open(val query: String, val type: ContentType? = null) : VoiceCommand
    data class Search(val query: String) : VoiceCommand
}

/**
 * Interpreta a fala em português. Puro Kotlin, sem Android: cada frase aceita
 * tem teste em VoiceCommandParserTest. Texto que não casa com nenhum comando
 * vira [VoiceCommand.Open] — falar só "Globo" já abre o canal.
 */
object VoiceCommandParser {

    private const val VERB =
        "(?:ir|vai|va|muda|mudar|troca|trocar|coloca|colocar|poe|bota|botar|abre|abrir|abra|" +
            "sintoniza|sintonizar|assistir|assiste|ver|passa|passar|mostra|mostrar|mostre|toca|tocar|" +
            "reproduzir|reproduz|lista|listar)"
    private const val PREP = "(?:(?:para|pra|pro|no|na|o|a|os|as|ao|em|de) )*"

    private val FILLER_START = Regex(
        "^(?:(?:ok|ei|hey) google|tarta tv|por favor|eu quero|quero|queria|gostaria de|pode) "
    )
    private val FILLER_END = Regex(" (?:por favor|(?:no|na|em) tarta ?tv|agora)$")

    private val NEXT = Regex(
        "^(?:proxim[oa]|seguinte|avancar?|pular?|passar?)$|" +
            "^(?:$VERB $PREP)?proximo canal$|^(?:$VERB $PREP)?canal seguinte$|" +
            "^(?:passa|passar|muda|mudar|troca|trocar|pula|pular|sobe|subir|avanca|avancar) (?:o |de |um )?canal$|" +
            "^mais um canal$|^canal (?:mais|acima)$|^proxim[oa] (?:episodio|filme|programa)$"
    )
    private val PREVIOUS = Regex(
        "^(?:anterior|volta|voltar|volte)$|" +
            "^(?:$VERB $PREP)?canal (?:anterior|de antes|menos|abaixo)$|" +
            "^(?:volta|voltar|volte|desce|descer|retorna|retornar) (?:o |de |um |para o |pro |ao )?canal(?: anterior)?$|" +
            "^(?:episodio|filme|programa) anterior$"
    )
    private val PAUSE = Regex(
        "^(?:pausa|pausar|pause|parar|para|pare|stop)(?: (?:o |a )?(?:video|canal|filme|tv|reproducao))?$"
    )
    private val PLAY = Regex(
        "^(?:continua|continuar|continue|reproduzir|reproduz|play|dar? play|retoma|retomar|despausar?|tocar?)" +
            "(?: (?:o |a )?(?:video|canal|filme|reproducao))?$"
    )
    private val UNMUTE = Regex(
        "^(?:(?:ativar?|ligar?|voltar?|devolver?|colocar?) (?:o )?(?:som|audio)|tirar? do mudo|com som|desmutar?)$"
    )
    private val MUTE = Regex(
        "^(?:silenciar?|silencio|mudo|mutar?|sem som|(?:colocar?|deixar?|por|poe) no mudo|" +
            "(?:tirar?|desligar?|cortar?) (?:o )?(?:som|audio))(?: (?:o |a )?(?:canal|video|tv))?$"
    )
    private val TRACKS = Regex(
        "^(?:(?:alterar?|mudar?|trocar?|escolher?|selecionar?|abrir?|ativar?|ligar?|colocar?|desativar?|tirar?) )?" +
            "(?:(?:o|a|as|de|do) )*(?:audio|legendas?|idioma|faixas?)(?: (?:e|ou|do|da|de) .+)?$"
    )
    private val SEARCH = Regex("^(?:buscar?|procurar?|pesquisar?)(?: por| pelo| pela)? (.+)$")
    private val CATEGORY = Regex(
        "^(?:$VERB )?$PREP(?:(canais|filmes|series) )?(?:(?:da|de|do|na|a) )?categoria (?:de |do |da )?(.+)$"
    )
    private val KIND_OF = Regex("^(?:$VERB )?$PREP(canais|filmes|series) d(?:e|a|o|as|os) (.+)$")
    private val SHOW = Regex("^(?:mostra|mostrar|mostre|lista|listar) $PREP(.+)$")
    private val CHANNEL = Regex("^(?:$VERB )?${PREP}canal (?:numero )?(.+)$")
    private val TYPED = Regex("^(?:$VERB )?$PREP(filme|serie|programa) (.+)$")
    private val VERB_PREFIX = Regex("^$VERB $PREP")
    private val NUMBER_WITH_VERB = Regex("^(?:$VERB )?$PREP(?:numero )?(.+)$")

    private val SECTIONS = mapOf(
        "filmes" to "movies", "series" to "series", "favoritos" to "favorites",
        "ao vivo" to "live", "tv ao vivo" to "live", "canais" to "live",
        "canais ao vivo" to "live", "inicio" to "home", "tela inicial" to "home",
        "minha lista" to "watchlist", "configuracoes" to "settings"
    )

    fun parse(raw: String): VoiceCommand? {
        var t = normalize(raw)
        while (true) {
            val next = t.replace(FILLER_END, "").replace(FILLER_START, "")
            if (next == t) break
            t = next
        }
        if (t.isBlank()) return null

        // Frases fechadas primeiro: "canal anterior" não é um canal chamado "anterior".
        when {
            NEXT.matches(t) -> return VoiceCommand.NextChannel
            PREVIOUS.matches(t) -> return VoiceCommand.PreviousChannel
            PAUSE.matches(t) -> return VoiceCommand.Pause
            PLAY.matches(t) -> return VoiceCommand.Play
            UNMUTE.matches(t) -> return VoiceCommand.Unmute
            MUTE.matches(t) -> return VoiceCommand.Mute
            TRACKS.matches(t) -> return VoiceCommand.Tracks
        }
        SEARCH.matchEntire(t)?.let { return VoiceCommand.Search(it.groupValues[1]) }
        CATEGORY.matchEntire(t)?.let {
            return VoiceCommand.Category(it.groupValues[2], kindOf(it.groupValues[1]))
        }
        SECTIONS[t.replace(VERB_PREFIX, "")]?.let { return VoiceCommand.Section(it) }
        KIND_OF.matchEntire(t)?.let {
            return VoiceCommand.Category(it.groupValues[2], kindOf(it.groupValues[1]))
        }
        CHANNEL.matchEntire(t)?.let {
            val rest = it.groupValues[1]
            val n = numberOf(rest)
            return if (n != null) VoiceCommand.ChannelNumber(n)
            else VoiceCommand.Open(rest, ContentType.LIVE)
        }
        NUMBER_WITH_VERB.matchEntire(t)?.let { m ->
            numberOf(m.groupValues[1])?.let { return VoiceCommand.ChannelNumber(it) }
        }
        SHOW.matchEntire(t)?.let { return VoiceCommand.Category(it.groupValues[1], orOpen = true) }
        TYPED.matchEntire(t)?.let {
            val type = when (it.groupValues[1]) {
                "filme" -> ContentType.MOVIE
                "serie" -> ContentType.SERIES
                else -> null
            }
            return VoiceCommand.Open(it.groupValues[2], type)
        }
        return VoiceCommand.Open(t.replace(VERB_PREFIX, "").ifBlank { t })
    }

    private fun kindOf(word: String): ContentType? = when (word) {
        "canais" -> ContentType.LIVE
        "filmes" -> ContentType.MOVIE
        "series" -> ContentType.SERIES
        else -> null
    }

    /** Minúsculas, sem acento e só com letras, números e espaços simples. */
    fun normalize(raw: String): String =
        Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
            .filter { it.category != CharCategory.NON_SPACING_MARK }
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .trim()
            .replace(Regex(" +"), " ")

    private val NUMBERS = mapOf(
        "zero" to 0, "um" to 1, "uma" to 1, "dois" to 2, "duas" to 2, "tres" to 3, "quatro" to 4,
        "cinco" to 5, "seis" to 6, "meia" to 6, "sete" to 7, "oito" to 8, "nove" to 9, "dez" to 10,
        "onze" to 11, "doze" to 12, "treze" to 13, "quatorze" to 14, "catorze" to 14, "quinze" to 15,
        "dezesseis" to 16, "dezessete" to 17, "dezoito" to 18, "dezenove" to 19, "vinte" to 20,
        "trinta" to 30, "quarenta" to 40, "cinquenta" to 50, "sessenta" to 60, "setenta" to 70,
        "oitenta" to 80, "noventa" to 90, "cem" to 100, "cento" to 100, "duzentos" to 200,
        "trezentos" to 300, "quatrocentos" to 400, "quinhentos" to 500, "seiscentos" to 600,
        "setecentos" to 700, "oitocentos" to 800, "novecentos" to 900
    )

    /** "105", "cento e cinco" e "um zero cinco" → 105; null se não for número. */
    fun numberOf(text: String): Int? {
        val tokens = text.split(' ').filter { it.isNotBlank() && it != "e" }
        if (tokens.isEmpty()) return null
        if (tokens.all { t -> t.all { it in '0'..'9' } }) return tokens.joinToString("").toIntOrNull()
        val values = tokens.map { NUMBERS[it] ?: return null }
        return if (values.size > 1 && values.all { it < 10 }) values.joinToString("").toIntOrNull()
        else values.sum()
    }

    /** "espn dois" → "espn 2", como os canais costumam ser escritos. */
    fun digitsForWords(text: String): String =
        text.split(' ').joinToString(" ") { w -> NUMBERS[w]?.takeIf { it in 2..20 }?.toString() ?: w }
}
