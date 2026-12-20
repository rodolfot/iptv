package com.iptv.app.voice

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import com.iptv.app.TestApp
import com.iptv.app.data.cache.ContentRules
import com.iptv.app.domain.model.ContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Entradas externas (#52) e a regra do que elas podem mostrar. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [33])
class ExternalRequestTest {
    private fun link(uri: String) = ExternalRequest.from(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))

    @Test
    fun `deep links`() {
        assertEquals(ExternalRequest.Channel("5"), link("tartatv://canal/5"))
        assertEquals(ExternalRequest.Channel("Globo SP"), link("tartatv://canal/Globo%20SP"))
        assertEquals(ExternalRequest.Category("esportes"), link("tartatv://categoria/esportes"))
        assertTrue(link("tartatv://play?kind=LIVE&id=9&title=X") is ExternalRequest.Play)
        assertNull(link("tartatv://canal"))
        assertNull(link("tartatv://home"))
        assertNull(link("https://canal/5"))
    }

    @Test
    fun `acoes do sistema`() {
        fun action(name: String, key: String = SearchManager.QUERY) =
            ExternalRequest.from(Intent(name).putExtra(key, "globo"))
        assertEquals(ExternalRequest.Search("globo"), action(Intent.ACTION_SEARCH))
        assertEquals(ExternalRequest.Voice("globo"), action("android.media.action.MEDIA_PLAY_FROM_SEARCH"))
        assertEquals(ExternalRequest.Voice("globo"), action(ExternalRequest.ACTION_VOICE_COMMAND, "texto"))
        assertNull(ExternalRequest.from(Intent(Intent.ACTION_MAIN)))
    }

    @Test
    fun `adulto e perfil infantil`() {
        val adult = setOf(ContentType.LIVE to "18")
        fun rules(kids: Boolean = false, allowed: Set<String> = emptySet(), unlocked: Boolean = false) =
            ContentRules(adult, kids, allowed, unlocked)
        assertFalse(rules().isVisible(ContentType.LIVE, "18"))
        assertTrue(rules(unlocked = true).isVisible(ContentType.LIVE, "18"))
        assertFalse(rules(kids = true, unlocked = true).isVisible(ContentType.LIVE, "18"))
        assertTrue(rules().isVisible(ContentType.MOVIE, "18"))
        val kids = rules(kids = true, allowed = setOf("live:1"))
        assertTrue(kids.isVisible(ContentType.LIVE, "1"))
        assertFalse(kids.isVisible(ContentType.LIVE, "2"))
        assertFalse(kids.isVisible(ContentType.LIVE, null))
    }
}
