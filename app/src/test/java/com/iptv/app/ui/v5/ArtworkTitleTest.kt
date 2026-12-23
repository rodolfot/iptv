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
