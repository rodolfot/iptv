@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.iptv.app.subtitle

import androidx.media3.common.text.Cue
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.text.subrip.SubripParser
import androidx.media3.extractor.text.webvtt.WebvttParser
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Legenda externa (#45): SRT ou VTT lido pelos parsers do próprio Media3 e
 * desenhado pelo app por cima do vídeo ([SubtitleTrack.at]). Não passa pelo
 * player, então ajustar o atraso não recarrega o vídeo.
 */
object SubtitleFile {
    /** Legendas de filme ficam em ~100 KB; acima disso não é legenda. */
    const val MAX_BYTES = 2 * 1024 * 1024

    enum class Format(val extension: String) { SRT("srt"), VTT("vtt") }

    /** Texto do arquivo: BOM UTF-8/UTF-16, UTF-8 válido ou, senão,
     *  Windows-1252 (o formato da maioria das legendas em português). */
    fun decode(bytes: ByteArray): String {
        fun startsWith(vararg b: Int) =
            bytes.size >= b.size && b.indices.all { bytes[it] == b[it].toByte() }
        return when {
            startsWith(0xEF, 0xBB, 0xBF) -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            startsWith(0xFF, 0xFE) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            startsWith(0xFE, 0xFF) -> String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> strictUtf8(bytes) ?: String(bytes, Charset.forName("windows-1252"))
        }
    }

    private fun strictUtf8(bytes: ByteArray): String? = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (_: CharacterCodingException) {
        null
    }

    /** VTT começa com "WEBVTT"; SRT tem "-->" nos tempos. Outro texto: null. */
    fun detect(text: String): Format? {
        val head = text.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return when {
            head.startsWith("WEBVTT") -> Format.VTT
            text.contains("-->") -> Format.SRT
            else -> null
        }
    }

    /** Lê a legenda; null quando não é SRT/VTT ou não tem nenhuma fala. */
    fun parse(text: String, format: Format): SubtitleTrack? {
        // SRT sem linha em branco no fim perde a última fala em alguns parsers.
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n').trimEnd() + "\n\n"
        val bytes = normalized.toByteArray(Charsets.UTF_8)
        val parser: SubtitleParser = when (format) {
            Format.SRT -> SubripParser()
            Format.VTT -> WebvttParser()
        }
        val out = ArrayList<CuesWithTiming>()
        runCatching {
            parser.parse(bytes, SubtitleParser.OutputOptions.allCues()) { out.add(it) }
        }.onFailure { return null }
        val timed = out.filter { it.cues.isNotEmpty() && it.durationUs > 0 }
        return if (timed.isEmpty()) null else SubtitleTrack(timed.sortedBy { it.startTimeUs })
    }

    /** decode + detect + parse. */
    fun read(bytes: ByteArray): Pair<Format, SubtitleTrack>? {
        val text = decode(bytes)
        val format = detect(text) ?: return null
        val track = parse(text, format) ?: return null
        return format to track
    }
}

/** Falas com tempo; [at] devolve as que estão na tela num instante. */
class SubtitleTrack(private val entries: List<CuesWithTiming>) {
    val size: Int get() = entries.size

    /** Falas visíveis em [positionUs] (posição do vídeo menos o atraso). */
    fun at(positionUs: Long): List<Cue> {
        if (entries.isEmpty()) return emptyList()
        // Última fala que começou até agora; as anteriores que ainda não
        // terminaram (falas sobrepostas) entram também.
        var lo = 0
        var hi = entries.lastIndex
        var last = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (entries[mid].startTimeUs <= positionUs) {
                last = mid; lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (last < 0) return emptyList()
        val shown = ArrayList<Cue>(2)
        var i = last
        // Falas longas sobrepostas são raras; 20 para trás cobre com folga.
        while (i >= 0 && i > last - 20) {
            val e = entries[i]
            if (positionUs < e.endTimeUs) shown.addAll(0, e.cues)
            i--
        }
        return shown
    }
}
