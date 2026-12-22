@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.iptv.app.ui.player

import android.content.Context
import androidx.annotation.StringRes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Tracks
import com.iptv.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** Formato de áudio preferido (Configurações → Áudio, #56). */
enum class AudioPreferredFormat(@StringRes val label: Int, val maxChannels: Int) {
    AUTO(R.string.audio_pref_auto, Int.MAX_VALUE),
    STEREO(R.string.audio_pref_stereo, 2),
    SURROUND_51(R.string.audio_pref_51, 6),
    SURROUND_71(R.string.audio_pref_71, Int.MAX_VALUE)
}

/** O que importa de uma faixa de áudio para escolher, sem depender do Media3. */
data class AudioTrackAttrs(
    val group: Int,
    val track: Int,
    val language: String?,
    val family: AudioCodecFamily,
    val channels: Int,
    /** O aparelho toca a faixa (decoder ou passthrough). */
    val supported: Boolean,
    /** Vai em bitstream para o receiver (passthrough ligado e a saída aceita). */
    val bitstream: Boolean,
    val selected: Boolean
)

/**
 * Escolha manual guardada por canal, filme ou série e por perfil (#56).
 * Guarda os atributos da faixa (idioma, codec, canais), não a posição: a
 * ordem das faixas muda entre episódios e entre conexões do mesmo canal.
 */
data class SavedAudioChoice(
    val language: String?,
    val family: AudioCodecFamily,
    val channels: Int,
    /** Escolheu "Decodificar no aparelho (PCM)". */
    val pcm: Boolean = false
) {
    fun toJson(): String = JSONObject()
        .put("l", language ?: "")
        .put("f", family.name)
        .put("c", channels)
        .put("p", pcm)
        .toString()

    companion object {
        fun fromJson(s: String): SavedAudioChoice? = runCatching {
            val o = JSONObject(s)
            SavedAudioChoice(
                language = o.optString("l").ifBlank { null },
                family = runCatching { AudioCodecFamily.valueOf(o.optString("f")) }.getOrDefault(AudioCodecFamily.OTHER),
                channels = o.optInt("c", 0),
                pcm = o.optBoolean("p", false)
            )
        }.getOrNull()

        fun of(t: AudioTrackAttrs, pcm: Boolean = false) = SavedAudioChoice(t.language, t.family, t.channels, pcm)
    }
}

object AudioAuto {

    /** Mesmo idioma: "und"/vazio contam como "sem idioma". */
    fun sameLanguage(a: String?, b: String?): Boolean = norm(a) == norm(b)

    private fun norm(l: String?): String? =
        l?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != C.LANGUAGE_UNDETERMINED }
            ?.substringBefore('-')

    /**
     * Melhor faixa para o modo automático: fica no idioma que o player já
     * escolheu (idioma do aparelho/padrão do conteúdo) e, dentro dele, Atmos
     * em bitstream > 7.1 > 5.1 > 2.1 > estéreo, sem passar do formato
     * preferido. Canais decodificados no aparelho são limitados ao que a
     * saída aceita ([outputMaxChannels]); em bitstream quem decide é o receiver.
     */
    fun pickBest(
        tracks: List<AudioTrackAttrs>,
        pref: AudioPreferredFormat,
        outputMaxChannels: Int
    ): AudioTrackAttrs? {
        val playable = tracks.filter { it.supported }
        if (playable.isEmpty()) return null
        val current = playable.firstOrNull { it.selected }
        val pool = if (current != null) playable.filter { sameLanguage(it.language, current.language) } else playable
        val cap = pref.maxChannels
        val atmosAllowed = pref == AudioPreferredFormat.AUTO || pref == AudioPreferredFormat.SURROUND_71
        return pool.maxWithOrNull(
            // O limite do formato preferido vale pelos canais da faixa (estéreo de
            // verdade ganha de um 5.1 que a TV só reduziria para dois).
            compareBy<AudioTrackAttrs> { effectiveChannels(it, Int.MAX_VALUE) <= cap }
                // Atmos fica acima de tudo, mas só quando o receiver recebe o Atmos.
                .thenBy { atmosAllowed && it.bitstream && it.family == AudioCodecFamily.DOLBY_ATMOS }
                .thenBy { minOf(effectiveChannels(it, outputMaxChannels), cap) }
                .thenBy { it.bitstream }
                // Empate: menos canais acima do limite, depois a que já está.
                .thenBy { -effectiveChannels(it, outputMaxChannels) }
                .thenBy { it.selected }
        )
    }

    /** Canais que de fato chegam: decodificado no aparelho, até o limite da saída. */
    private fun effectiveChannels(t: AudioTrackAttrs, outputMaxChannels: Int): Int {
        val ch = when {
            t.channels <= 0 -> 2
            // E-AC-3 JOC em HLS anuncia "16" canais (objetos): conta como 7.1.
            t.channels > 8 -> 8
            else -> t.channels
        }
        return if (t.bitstream) ch else minOf(ch, outputMaxChannels.coerceAtLeast(2))
    }

    /**
     * Faixa que corresponde à escolha guardada: idioma + codec + canais, depois
     * idioma + canais, depois idioma + codec, depois só idioma.
     */
    fun matchSaved(tracks: List<AudioTrackAttrs>, saved: SavedAudioChoice): AudioTrackAttrs? {
        val playable = tracks.filter { it.supported }
        val lang = playable.filter { sameLanguage(it.language, saved.language) }
        return lang.firstOrNull { it.family == saved.family && it.channels == saved.channels }
            ?: lang.firstOrNull { it.channels == saved.channels }
            ?: lang.firstOrNull { it.family == saved.family }
            ?: lang.firstOrNull()
    }

    /** Faixas de áudio do conteúdo, com o que a saída atual aceita. */
    fun attrs(context: Context, tracks: Tracks, passthrough: Boolean): List<AudioTrackAttrs> {
        val out = mutableListOf<AudioTrackAttrs>()
        tracks.groups.forEachIndexed { gi, g ->
            if (g.type != C.TRACK_TYPE_AUDIO) return@forEachIndexed
            for (i in 0 until g.length) {
                val f = g.getTrackFormat(i)
                out += attrsOf(gi, i, f, g.isTrackSupported(i), g.isTrackSelected(i),
                    passthrough && ImmersiveAudio.outputSupportsBitstream(context, f))
            }
        }
        return out
    }

    fun attrsOf(group: Int, track: Int, f: Format, supported: Boolean, selected: Boolean, bitstream: Boolean) =
        AudioTrackAttrs(
            group = group,
            track = track,
            language = f.language,
            family = ImmersiveAudio.familyOf(f),
            channels = if (f.channelCount == Format.NO_VALUE) 0 else f.channelCount,
            supported = supported,
            bitstream = bitstream && ImmersiveAudio.familyOf(f) != AudioCodecFamily.OTHER,
            selected = selected
        )

    /** Canais PCM que a saída atual aceita (HDMI com receiver: até 8). */
    @Suppress("DEPRECATION")
    fun outputMaxChannels(context: Context): Int = runCatching {
        androidx.media3.exoplayer.audio.AudioCapabilities.getCapabilities(context).maxChannelCount
    }.getOrDefault(2).coerceAtLeast(2)
}

/**
 * Formato preferido e escolhas manuais de áudio (#56), em SharedPreferences:
 * lidas sem suspender quando as faixas chegam, e "Limpar" apaga tudo de uma vez.
 */
@Singleton
class AudioChoiceStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _preferred = MutableStateFlow(readPreferred())
    val preferred: StateFlow<AudioPreferredFormat> = _preferred.asStateFlow()

    private fun readPreferred() = runCatching {
        AudioPreferredFormat.valueOf(prefs.getString(KEY_PREF, null) ?: "")
    }.getOrDefault(AudioPreferredFormat.AUTO)

    fun setPreferred(value: AudioPreferredFormat) {
        prefs.edit().putString(KEY_PREF, value.name).apply()
        _preferred.value = value
    }

    private fun key(profileId: String, contentKey: String) = "c/$profileId/$contentKey"

    fun load(profileId: String, contentKey: String): SavedAudioChoice? =
        prefs.getString(key(profileId, contentKey), null)?.let { SavedAudioChoice.fromJson(it) }

    fun save(profileId: String, contentKey: String, choice: SavedAudioChoice?) {
        val e = prefs.edit()
        if (choice == null) e.remove(key(profileId, contentKey)) else e.putString(key(profileId, contentKey), choice.toJson())
        e.apply()
    }

    /** Quantas escolhas guardadas (todas os perfis). */
    fun count(): Int = prefs.all.keys.count { it.startsWith("c/") }

    /** "Limpar escolhas de áudio por canal": todos os perfis e conteúdos. */
    fun clearChoices() {
        val e = prefs.edit()
        prefs.all.keys.filter { it.startsWith("c/") }.forEach { e.remove(it) }
        e.apply()
    }

    private companion object {
        const val PREFS = "tartatv_audio"
        const val KEY_PREF = "preferred"
    }
}
