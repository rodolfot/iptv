package com.iptv.app.data.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramReminderTest {
    private val r = ProgramReminder(7, "Canal", "Jogo", startMs = 1_000_000L, stopMs = 4_000_000L)

    @Test fun `avisa um minuto antes e durante o programa`() {
        assertFalse(r.isDue(1_000_000L - 60_001L))
        assertTrue(r.isDue(1_000_000L - 60_000L))
        assertTrue(r.isDue(3_999_999L))
        assertFalse(r.isDue(4_000_000L))
    }

    @Test fun `programa sem duracao ainda avisa por um minuto`() {
        val z = r.copy(stopMs = r.startMs)
        assertTrue(z.isDue(r.startMs + 59_000L))
        assertFalse(z.isDue(r.startMs + 60_000L))
    }

    @Test fun `id por canal e inicio`() = assertEquals("7_1000000", r.id)
}
