package com.iptv.app.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.iptv.app.domain.model.ContentType
import kotlinx.coroutines.flow.Flow

/**
 * Item alterado localmente que ainda não foi enviado à conta (#48).
 * Alimentada por gatilhos do SQLite ([SyncTriggers]): qualquer tela que grave
 * favoritos, "Quero ver" ou progresso entra na fila sem precisar saber da
 * sincronização. Guarda só a chave; o conteúdo é lido na hora do envio — se a
 * linha não existe mais, vai como remoção, com [at] como hora da remoção.
 */
@Entity(tableName = "sync_outbox", primaryKeys = ["kind", "profileId", "itemKey"])
data class SyncOutboxEntity(
    val kind: String,
    val profileId: String,
    val itemKey: String,
    val at: Long
)

/** Linha única (id 0): `applying = 1` enquanto alterações da conta são gravadas, para não voltarem à fila. */
@Entity(tableName = "sync_control")
data class SyncControlEntity(
    @PrimaryKey val id: Int = 0,
    val applying: Int = 0
)

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_outbox ORDER BY at LIMIT :limit")
    suspend fun pending(limit: Int): List<SyncOutboxEntity>

    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox WHERE kind = :kind AND profileId = :profileId AND itemKey = :itemKey")
    suspend fun outboxEntry(kind: String, profileId: String, itemKey: String): SyncOutboxEntity?

    /** Remove da fila só se não mudou de novo durante o envio. */
    @Query("DELETE FROM sync_outbox WHERE kind = :kind AND profileId = :profileId AND itemKey = :itemKey AND at = :at")
    suspend fun ack(kind: String, profileId: String, itemKey: String, at: Long)

    @Query("DELETE FROM sync_outbox WHERE kind = :kind AND profileId = :profileId AND itemKey = :itemKey")
    suspend fun dropOutbox(kind: String, profileId: String, itemKey: String)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearOutbox()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setControl(control: SyncControlEntity)

    // Primeira conexão: tudo o que já existe entra na fila.
    @Query("INSERT OR IGNORE INTO sync_outbox SELECT 'fav', profileId, type || ':' || itemId, addedAt FROM favorites")
    suspend fun enqueueAllFavorites()

    @Query("INSERT OR IGNORE INTO sync_outbox SELECT 'watch', profileId, type || ':' || itemId, addedAt FROM watchlist")
    suspend fun enqueueAllWatchlist()

    @Query("INSERT OR IGNORE INTO sync_outbox SELECT 'movie', profileId, CAST(movieId AS TEXT), updatedAt FROM movie_progress")
    suspend fun enqueueAllMovies()

    @Query("INSERT OR IGNORE INTO sync_outbox SELECT 'episode', profileId, episodeId, updatedAt FROM episode_progress")
    suspend fun enqueueAllEpisodes()

    @Query("INSERT OR IGNORE INTO sync_outbox SELECT 'series', profileId, CAST(seriesId AS TEXT), updatedAt FROM series_progress")
    suspend fun enqueueAllSeries()

    // Leitura e gravação das linhas sincronizadas.
    @Query("SELECT * FROM favorites WHERE profileId = :profileId AND type = :type AND itemId = :id")
    suspend fun favorite(profileId: String, type: ContentType, id: Int): FavoriteEntity?

    @Query("SELECT * FROM watchlist WHERE profileId = :profileId AND type = :type AND itemId = :id")
    suspend fun watchlist(profileId: String, type: ContentType, id: Int): WatchlistEntity?

    @Query("SELECT * FROM movie_progress WHERE profileId = :profileId AND movieId = :id")
    suspend fun movie(profileId: String, id: Int): MovieProgressEntity?

    @Query("SELECT * FROM episode_progress WHERE profileId = :profileId AND episodeId = :id")
    suspend fun episode(profileId: String, id: String): EpisodeProgressEntity?

    @Query("SELECT * FROM series_progress WHERE profileId = :profileId AND seriesId = :id")
    suspend fun series(profileId: String, id: Int): SeriesProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putFavorite(e: FavoriteEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putWatchlist(e: WatchlistEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMovie(e: MovieProgressEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putEpisode(e: EpisodeProgressEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSeries(e: SeriesProgressEntity)

    @Query("DELETE FROM favorites WHERE profileId = :profileId AND type = :type AND itemId = :id")
    suspend fun deleteFavorite(profileId: String, type: ContentType, id: Int)

    @Query("DELETE FROM watchlist WHERE profileId = :profileId AND type = :type AND itemId = :id")
    suspend fun deleteWatchlist(profileId: String, type: ContentType, id: Int)

    @Query("DELETE FROM movie_progress WHERE profileId = :profileId AND movieId = :id")
    suspend fun deleteMovie(profileId: String, id: Int)

    @Query("DELETE FROM episode_progress WHERE profileId = :profileId AND episodeId = :id")
    suspend fun deleteEpisode(profileId: String, id: String)

    @Query("DELETE FROM series_progress WHERE profileId = :profileId AND seriesId = :id")
    suspend fun deleteSeries(profileId: String, id: Int)
}

/**
 * Gatilhos que põem na fila [SyncOutboxEntity] toda gravação ou remoção nas
 * tabelas sincronizadas — exceto enquanto a própria sincronização grava o que
 * veio da conta (`sync_control.applying = 1`). Criados ao abrir o banco
 * (instalação nova ou atualização), idempotentes.
 */
object SyncTriggers {
    private const val NOW_MS = "CAST((julianday('now') - 2440587.5) * 86400000 AS INTEGER)"
    private const val ACTIVE = "IFNULL((SELECT applying FROM sync_control WHERE id = 0), 0) = 0"

    private data class Table(val name: String, val kind: String, val key: (String) -> String)

    private val tables = listOf(
        Table("favorites", "fav") { "$it.type || ':' || $it.itemId" },
        Table("watchlist", "watch") { "$it.type || ':' || $it.itemId" },
        Table("movie_progress", "movie") { "CAST($it.movieId AS TEXT)" },
        Table("episode_progress", "episode") { "$it.episodeId" },
        Table("series_progress", "series") { "CAST($it.seriesId AS TEXT)" },
    )

    fun statements(): List<String> = tables.flatMap { t ->
        listOf("INSERT" to "NEW", "UPDATE" to "NEW", "DELETE" to "OLD").map { (op, row) ->
            "CREATE TRIGGER IF NOT EXISTS sync_${t.kind}_${op.lowercase()} AFTER $op ON ${t.name} " +
                "WHEN $ACTIVE BEGIN " +
                "INSERT OR REPLACE INTO sync_outbox(kind, profileId, itemKey, at) " +
                "VALUES('${t.kind}', $row.profileId, ${t.key(row)}, $NOW_MS); END"
        }
    }

    val callback = object : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) {
            statements().forEach(db::execSQL)
        }
    }
}
