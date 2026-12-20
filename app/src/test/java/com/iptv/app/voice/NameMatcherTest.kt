package com.iptv.app.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class NameMatcherTest {
    private fun score(spoken: String, name: String) = NameMatcher.score(NameMatcher.Query(spoken), name)

    @Test
    fun `ignora prefixo, qualidade, acento e espacos`() {
        assertEquals(NameMatcher.EXACT, score("globo", "BR: Globo [FHD]"))
        assertEquals(NameMatcher.EXACT, score("sport tv", "SporTV HD"))
        assertEquals(NameMatcher.EXACT, score("espn dois", "ESPN 2 HD"))
        assertEquals(NameMatcher.EXACT, score("telecine ação", "TELECINE ACAO HD"))
        assertEquals(NameMatcher.EXACT, score("esporte", "Canais | Esportes"))
    }

    @Test
    fun `qualidade falada desempata`() {
        assertEquals(NameMatcher.IDENTICAL, score("globo hd", "Globo HD"))
        assertEquals(NameMatcher.EXACT, score("globo hd", "Globo FHD"))
    }

    @Test
    fun `parecidos ficam abaixo do exato`() {
        assertEquals(NameMatcher.PREFIX, score("globo", "Globo News HD"))
        assertEquals(NameMatcher.PARTIAL, score("news", "Globo News HD"))
        assertEquals(NameMatcher.NONE, score("globo", "SBT"))
    }

    @Test
    fun `numero falado nao casa com numero maior`() {
        assertEquals(NameMatcher.NONE, score("espn 2", "ESPN 21"))
        assertEquals(NameMatcher.NONE, score("espn 2", "ESPN Extra 21"))
    }
}
