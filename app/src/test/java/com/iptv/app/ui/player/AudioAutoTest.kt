package com.iptv.app.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AudioAutoTest {
    private var n = 0
    private fun t(
        lang: String?, ch: Int, fam: AudioCodecFamily = AudioCodecFamily.OTHER,
        bitstream: Boolean = false, selected: Boolean = false, supported: Boolean = true
    ) = AudioTrackAttrs(0, n++, lang, fam, ch, supported, bitstream, selected)

    @Test
    fun `automatico prefere mais canais no mesmo idioma`() {
        val stereo = t("por", 2, selected = true)
        val five = t("por", 6)
        val eng71 = t("eng", 8)
        assertEquals(five, AudioAuto.pickBest(listOf(stereo, five, eng71), AudioPreferredFormat.AUTO, 8))
    }

    @Test
    fun `Atmos em bitstream ganha de 7_1 PCM, sem receiver nao`() {
        val pcm71 = t("eng", 8, selected = true)
        val atmos = t("eng", 6, AudioCodecFamily.DOLBY_ATMOS, bitstream = true)
        assertEquals(atmos, AudioAuto.pickBest(listOf(pcm71, atmos), AudioPreferredFormat.AUTO, 8))
        val atmosDecoded = atmos.copy(bitstream = false)
        assertEquals(pcm71, AudioAuto.pickBest(listOf(pcm71, atmosDecoded), AudioPreferredFormat.AUTO, 8))
    }

    @Test
    fun `saida estereo nao troca a faixa sem ganho`() {
        val stereo = t("por", 2, selected = true)
        val five = t("por", 6)
        assertEquals(stereo, AudioAuto.pickBest(listOf(stereo, five), AudioPreferredFormat.AUTO, 2))
    }

    @Test
    fun `formato preferido limita os canais`() {
        val stereo = t("por", 2)
        val five = t("por", 6, selected = true)
        val seven = t("por", 8)
        assertEquals(stereo, AudioAuto.pickBest(listOf(stereo, five, seven), AudioPreferredFormat.STEREO, 8))
        assertEquals(five, AudioAuto.pickBest(listOf(stereo, five, seven), AudioPreferredFormat.SURROUND_51, 8))
        assertEquals(seven, AudioAuto.pickBest(listOf(stereo, five, seven), AudioPreferredFormat.SURROUND_71, 8))
        // Saída estéreo: a preferência estéreo ainda escolhe a faixa estéreo de verdade.
        assertEquals(stereo, AudioAuto.pickBest(listOf(stereo, five, seven), AudioPreferredFormat.STEREO, 2))
        // Só multicanal e preferência estéreo: o mais perto (5.1).
        assertEquals(five, AudioAuto.pickBest(listOf(five, seven), AudioPreferredFormat.STEREO, 8))
    }

    @Test
    fun `faixa que o aparelho nao toca fica de fora`() {
        val dts = t("por", 6, AudioCodecFamily.DTS, supported = false)
        val stereo = t("por", 2, selected = true)
        assertEquals(stereo, AudioAuto.pickBest(listOf(dts, stereo), AudioPreferredFormat.AUTO, 8))
        assertNull(AudioAuto.pickBest(listOf(dts), AudioPreferredFormat.AUTO, 8))
    }

    @Test
    fun `escolha guardada acha a faixa pelos atributos, nao pela posicao`() {
        val saved = SavedAudioChoice("eng", AudioCodecFamily.DOLBY_DIGITAL, 6)
        val por = t("por", 2, selected = true)
        val engStereo = t("eng", 2)
        val engAc3 = t("eng", 6, AudioCodecFamily.DOLBY_DIGITAL)
        assertEquals(engAc3, AudioAuto.matchSaved(listOf(por, engStereo, engAc3), saved))
        // Sem o mesmo codec: mesmo idioma e canais; depois só o idioma.
        val engAac6 = t("eng", 6)
        assertEquals(engAac6, AudioAuto.matchSaved(listOf(por, engStereo, engAac6), saved))
        assertEquals(engStereo, AudioAuto.matchSaved(listOf(por, engStereo), saved))
        assertNull(AudioAuto.matchSaved(listOf(por), saved))
    }

    @Test
    fun `idioma und e vazio contam como iguais`() {
        assertEquals(true, AudioAuto.sameLanguage(null, "und"))
        assertEquals(true, AudioAuto.sameLanguage("pt-BR", "pt"))
        assertEquals(false, AudioAuto.sameLanguage("por", "eng"))
    }
}
