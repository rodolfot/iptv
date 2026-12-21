package com.iptv.app.data.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.iptv.app.TestApp
import com.iptv.app.data.db.AppDatabase
import com.iptv.app.data.db.FavoriteEntity
import com.iptv.app.data.db.MovieProgressEntity
import com.iptv.app.data.db.SyncControlEntity
import com.iptv.app.data.db.SyncTriggers
import com.iptv.app.domain.model.ContentType
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [33])
class SyncCodecTest {

    @Test
    fun `perfil igual entre aparelhos so com a mesma lista e o mesmo nome`() {
        val a = SyncCodec.profileKey("http://Servidor.tv:8080/", "joao", "Sala ")
        assertEquals(a, SyncCodec.profileKey("https://servidor.tv:8080", "joao", "sala"))
        assertNotEquals(a, SyncCodec.profileKey("http://servidor.tv:8080", "maria", "Sala"))
        assertNotEquals(a, SyncCodec.profileKey("http://servidor.tv:8080", "joao", "Kids"))
        assertTrue(a.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun `chave de favorito ida e volta`() {
        assertEquals("LIVE:42", SyncCodec.favKey(ContentType.LIVE, 42))
        assertEquals(ContentType.MOVIE to 7, SyncCodec.parseFavKey("MOVIE:7"))
        assertNull(SyncCodec.parseFavKey("XYZ:7"))
        assertNull(SyncCodec.parseFavKey("LIVE:"))
    }

    @Test
    fun `progresso de filme ida e volta pelo JSON`() {
        val e = MovieProgressEntity("p1", 9, "Filme", null, "mp4", "3", 61_000, 7_200_000, false, 123L)
        val item = SyncItem("k".repeat(64), SyncKinds.MOVIE, "9", e.updatedAt, false, SyncCodec.encode(e))
        val back = SyncItem.fromJson(JSONObject(item.toJson().toString()))
        assertEquals(e, SyncCodec.movie("p1", 9, back.updatedAt, back.data))
    }

    @Test
    fun `mais recente vence, empate mantem o local`() {
        assertTrue(SyncRules.remoteWins(10, null))
        assertTrue(SyncRules.remoteWins(11, 10))
        assertFalse(SyncRules.remoteWins(10, 10))
        assertFalse(SyncRules.remoteWins(9, 10))
    }

    @Test
    fun `gatilhos poem na fila gravacoes e remocoes, mas nao o que veio da conta`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(SyncTriggers.callback)
            .build()
        val sync = db.syncDao()
        val fav = FavoriteEntity("p1", ContentType.LIVE, 42, "Canal", null, "1")
        db.favoriteDao().insert(fav)
        assertEquals(listOf("LIVE:42"), sync.pending(10).map { it.itemKey })

        sync.clearOutbox()
        db.favoriteDao().delete("p1", ContentType.LIVE, 42)
        val removed = sync.pending(10).single()
        assertEquals("fav", removed.kind)
        assertTrue(removed.at > 0)

        sync.clearOutbox()
        sync.setControl(SyncControlEntity(applying = 1))
        sync.putFavorite(fav)
        assertTrue(sync.pending(10).isEmpty())
        sync.setControl(SyncControlEntity(applying = 0))

        db.movieProgressDao().upsert(MovieProgressEntity("p1", 9, "F", null, null, null, 1, 2, false))
        assertEquals("movie" to "9", sync.pending(10).single().let { it.kind to it.itemKey })
        db.close()
    }
}
