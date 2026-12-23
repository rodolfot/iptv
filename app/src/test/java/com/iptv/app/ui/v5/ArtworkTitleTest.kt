package com.iptv.app.ui.v5

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtworkTitleTest {
    @Test fun stripsProviderTags() {
        assertEquals("The Boys", ArtworkResolver.norm("The Boys [L]"))
        assertEquals("Mira A Vida Depois do Divorcio", ArtworkResolver.norm("Mira A Vida Depois do Divorcio (2026) [L]"))
        assertEquals("Discovery Channel", ArtworkResolver.norm("BR: Discovery Channel [4K]"))
        assertEquals("TNT Series", ArtworkResolver.norm("TNT Series 4K"))
    }

    @Test fun keepsPlainTitles() {
        assertEquals("Noite em Lisboa", ArtworkResolver.norm("Noite em Lisboa"))
    }
}

class ArtworkSameTitleTest {
    @Test fun matchesIgnoringAccentsAndTags() {
        org.junit.Assert.assertTrue(ArtworkResolver.sameTitle("Glória Feita de Sangue", "Gloria Feita de Sangue [L]"))
        org.junit.Assert.assertTrue(ArtworkResolver.sameTitle("Paths of Glory: Remastered", "Paths of Glory"))
        org.junit.Assert.assertFalse(ArtworkResolver.sameTitle("Isabelle Drummond", "Glória Feita de Sangue"))
    }
}

class GenericEpisodeTitleTest {
    private fun g(t: String, s: String = "The Boys") = ArtworkResolver.isGenericEpisodeTitle(t, s)

    @Test fun detectsNumberOnlyTitles() {
        listOf("S01E01", "s1 e3", "1x03", "T2E05", "Episódio 3", "Episodio 12", "Episode 4", "Ep. 7", "Capítulo 9",
            "7", "", "The Boys S01E01", "The Boys - S02E03", "The Boys [L] S01E01").forEach {
            org.junit.Assert.assertTrue(it, g(it))
        }
    }

    @Test fun keepsRealTitles() {
        listOf("The Name of the Game", "O Nome do Jogo", "S01E01 - Pilot", "Episódio 3: A Volta", "The Boys - Pilot").forEach {
            org.junit.Assert.assertFalse(it, g(it))
        }
    }
}
