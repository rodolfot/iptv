package com.iptv.app.subtitle

import com.iptv.app.TestApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [33])
class SubtitleFileTest {

    private val srt = """
        1
        00:00:01,000 --> 00:00:03,000
        Ação e emoção

        2
        00:00:05,500 --> 00:00:07,000
        Segunda fala
    """.trimIndent()

    private fun texts(track: SubtitleTrack, ms: Long) = track.at(ms * 1000).map { it.text.toString() }

    @Test
    fun `SRT em UTF-8 mostra cada fala no seu tempo`() {
        val (format, track) = SubtitleFile.read(srt.toByteArray(Charsets.UTF_8))!!
        assertEquals(SubtitleFile.Format.SRT, format)
        assertEquals(emptyList<String>(), texts(track, 500))
        assertEquals(listOf("Ação e emoção"), texts(track, 2_000))
        assertEquals(emptyList<String>(), texts(track, 4_000))
        assertEquals(listOf("Segunda fala"), texts(track, 6_000))
        assertEquals(emptyList<String>(), texts(track, 7_500))
    }

    @Test
    fun `SRT em Windows-1252 mantém os acentos`() {
        val bytes = srt.replace("\n", "\r\n").toByteArray(charset("windows-1252"))
        val (_, track) = SubtitleFile.read(bytes)!!
        assertEquals(listOf("Ação e emoção"), texts(track, 2_000))
    }

    @Test
    fun `BOM UTF-8 e UTF-16 são reconhecidos`() {
        val utf8 = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + srt.toByteArray(Charsets.UTF_8)
        assertEquals(listOf("Ação e emoção"), texts(SubtitleFile.read(utf8)!!.second, 2_000))
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + srt.toByteArray(Charsets.UTF_16LE)
        assertEquals(listOf("Ação e emoção"), texts(SubtitleFile.read(utf16)!!.second, 2_000))
    }

    @Test
    fun `VTT é lido`() {
        val vtt = """
            WEBVTT

            00:00:01.000 --> 00:00:03.000
            Olá

            00:01:00.000 --> 00:01:02.000
            Até logo
        """.trimIndent()
        val (format, track) = SubtitleFile.read(vtt.toByteArray())!!
        assertEquals(SubtitleFile.Format.VTT, format)
        assertEquals(listOf("Olá"), texts(track, 1_500))
        assertEquals(listOf("Até logo"), texts(track, 61_000))
        assertEquals(emptyList<String>(), texts(track, 30_000))
    }

    @Test
    fun `atraso positivo mostra a fala mais tarde`() {
        val (_, track) = SubtitleFile.read(srt.toByteArray())!!
        val offsetMs = 2_000L
        // Vídeo em 3,5 s com 2 s de atraso = legenda em 1,5 s.
        assertEquals(listOf("Ação e emoção"), texts(track, 3_500 - offsetMs))
        assertEquals(emptyList<String>(), texts(track, 1_500 - offsetMs))
    }

    @Test
    fun `falas sobrepostas aparecem juntas`() {
        val overlap = """
            1
            00:00:01,000 --> 00:00:10,000
            Longa

            2
            00:00:02,000 --> 00:00:03,000
            Curta
        """.trimIndent()
        val (_, track) = SubtitleFile.read(overlap.toByteArray())!!
        assertEquals(listOf("Longa", "Curta"), texts(track, 2_500))
        assertEquals(listOf("Longa"), texts(track, 5_000))
    }

    @Test
    fun `arquivo que não é legenda é recusado`() {
        assertNull(SubtitleFile.read("<html>não encontrado</html>".toByteArray()))
        assertNull(SubtitleFile.read(ByteArray(0)))
        assertNull(SubtitleFile.read("WEBVTT\n\n".toByteArray()))
    }

    @Test
    fun `última fala sem linha em branco no fim não se perde`() {
        val (_, track) = SubtitleFile.read("1\n00:00:01,000 --> 00:00:02,000\nFim".toByteArray())!!
        assertEquals(1, track.size)
        assertTrue(texts(track, 1_500).isNotEmpty())
        assertNotNull(track)
    }
}
