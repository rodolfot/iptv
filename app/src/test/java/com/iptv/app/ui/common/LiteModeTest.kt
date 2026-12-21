package com.iptv.app.ui.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiteModeTest {
    @Test
    fun `automatico segue o aparelho, manual manda`() {
        assertTrue(LiteMode.resolve(LiteSetting.AUTO, lowEnd = true))
        assertFalse(LiteMode.resolve(LiteSetting.AUTO, lowEnd = false))
        assertTrue(LiteMode.resolve(LiteSetting.ON, lowEnd = false))
        assertFalse(LiteMode.resolve(LiteSetting.OFF, lowEnd = true))
    }
}
