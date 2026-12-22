package com.iptv.app.premium

import com.iptv.app.premium.LicenseManager.Companion.OFFLINE_GRACE_MS
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseLeaseTest {
    private val confirmed = 1_800_000_000_000L

    @Test fun `vale logo apos a confirmacao`() =
        assertTrue(LicenseManager.leaseValid(confirmed, confirmed))

    @Test fun `vale ate 1 dia sem confirmar`() =
        assertTrue(LicenseManager.leaseValid(confirmed + OFFLINE_GRACE_MS, confirmed))

    @Test fun `vence depois de 1 dia sem confirmar`() =
        assertFalse(LicenseManager.leaseValid(confirmed + OFFLINE_GRACE_MS + 1, confirmed))

    @Test fun `pequeno desvio de relogio para tras e tolerado`() =
        assertTrue(LicenseManager.leaseValid(confirmed - 5 * 60_000L, confirmed))

    @Test fun `relogio atrasado de proposito nao estende o prazo`() =
        assertFalse(LicenseManager.leaseValid(confirmed - 2 * 60 * 60_000L, confirmed))

    @Test fun `chave apagada no portal suspende`() =
        assertTrue(LicenseManager.isDeletedKey(404, "{\"error\":\"unknown\"}"))

    @Test fun `404 sem o corpo do portal nao suspende`() {
        assertFalse(LicenseManager.isDeletedKey(404, "<html>Not Found</html>"))
        assertFalse(LicenseManager.isDeletedKey(404, null))
        assertFalse(LicenseManager.isDeletedKey(500, "{\"error\":\"unknown\"}"))
    }
}
