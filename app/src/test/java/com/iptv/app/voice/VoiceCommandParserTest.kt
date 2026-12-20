package com.iptv.app.voice

import com.iptv.app.domain.model.ContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Frases aceitas pelo comando de voz (#52). */
class VoiceCommandParserTest {

    private fun check(expected: VoiceCommand?, vararg phrases: String) =
        phrases.forEach { assertEquals(it, expected, VoiceCommandParser.parse(it)) }

    @Test
    fun `troca de canal`() {
        check(
            VoiceCommand.NextChannel, "próximo canal", "Próximo", "passa o canal", "passar de canal",
            "mudar de canal", "canal seguinte", "ir para o próximo canal", "pula", "próximo episódio"
        )
        check(
            VoiceCommand.PreviousChannel, "canal anterior", "voltar canal", "volta o canal",
            "ir para o canal anterior", "voltar", "volta um canal", "anterior"
        )
    }

    @Test
    fun `canal por numero`() {
        check(
            VoiceCommand.ChannelNumber(5), "canal 5", "canal cinco", "ir para o canal 5",
            "coloca no canal número 5", "muda para o canal cinco por favor", "5"
        )
        check(VoiceCommand.ChannelNumber(105), "canal 105", "canal cento e cinco", "canal um zero cinco")
        check(VoiceCommand.ChannelNumber(25), "canal vinte e cinco")
    }

    @Test
    fun `canal, filme e serie por nome`() {
        check(VoiceCommand.Open("globo"), "abrir Globo", "Globo", "quero assistir Globo", "colocar na Globo")
        check(VoiceCommand.Open("globo", ContentType.LIVE), "ir para o canal Globo", "canal globo")
        check(VoiceCommand.Open("matrix", ContentType.MOVIE), "abrir o filme Matrix")
        check(VoiceCommand.Open("dark", ContentType.SERIES), "assistir a série Dark")
        check(VoiceCommand.Open("para todos"), "para todos")
        check(VoiceCommand.Open("por um fio"), "Por um Fio")
    }

    @Test
    fun `categoria e abas`() {
        check(
            VoiceCommand.Category("esportes"), "abrir categoria esportes", "categoria esportes",
            "quero a categoria de esportes"
        )
        check(
            VoiceCommand.Category("esportes", ContentType.LIVE), "quero canais da categoria esportes",
            "canais de esportes"
        )
        check(VoiceCommand.Category("terror", ContentType.MOVIE), "mostrar filmes de terror")
        check(VoiceCommand.Category("noticias", orOpen = true), "mostrar notícias")
        check(VoiceCommand.Section("movies"), "mostrar filmes", "filmes", "abrir filmes")
        check(VoiceCommand.Section("favorites"), "abrir favoritos")
        check(VoiceCommand.Search("harry potter"), "buscar Harry Potter", "procurar por harry potter")
    }

    @Test
    fun `controle de reproducao`() {
        check(VoiceCommand.Pause, "pausar", "pausa", "parar", "para", "pausar o vídeo")
        check(VoiceCommand.Play, "continuar", "reproduzir", "play", "dar play", "retomar")
        check(VoiceCommand.Mute, "silenciar", "mudo", "sem som", "tirar o som")
        check(VoiceCommand.Unmute, "ativar o som", "tirar do mudo", "voltar o som")
        check(
            VoiceCommand.Tracks, "alterar áudio", "trocar legenda", "mudar o idioma", "legendas",
            "alterar áudio e legenda"
        )
    }

    @Test
    fun `fala vazia nao vira comando`() {
        assertNull(VoiceCommandParser.parse("  "))
        assertNull(VoiceCommandParser.parse("…"))
    }
}
