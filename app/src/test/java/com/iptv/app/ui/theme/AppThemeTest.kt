package com.iptv.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeTest {
    @Test
    fun `Nova e Classica sao gratuitas, as demais Premium`() {
        assertFalse(AppThemeId.NEW.premium)
        assertFalse(AppThemeId.CLASSIC.premium)
        assertTrue(AppThemeId.HIGH_CONTRAST.premium)
        assertTrue(AppThemeId.NEUTRAL.premium)
    }

    @Test
    fun `sem Premium a aparencia paga volta para a Nova`() {
        assertEquals(AppThemeId.NEW, ThemeStore.effective(AppThemeId.HIGH_CONTRAST, hasPremium = false))
        assertEquals(AppThemeId.HIGH_CONTRAST, ThemeStore.effective(AppThemeId.HIGH_CONTRAST, hasPremium = true))
        assertEquals(AppThemeId.CLASSIC, ThemeStore.effective(AppThemeId.CLASSIC, hasPremium = false))
    }

    @Test
    fun `cada aparencia tem a sua paleta, escura`() {
        val palettes = AppThemeId.entries.map { AppPalettes.of(it) }
        assertEquals(palettes.size, palettes.toSet().size)
        // Sem tema claro: fundo sempre escuro e texto claro.
        palettes.forEach {
            assertTrue(luma(it.background) < 0.1f)
            assertTrue(luma(it.text) > 0.8f)
        }
    }

    private fun luma(c: androidx.compose.ui.graphics.Color) = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
}
