package com.iptv.app.data.sync

import com.iptv.app.data.db.EpisodeProgressEntity
import com.iptv.app.data.db.FavoriteEntity
import com.iptv.app.data.db.MovieProgressEntity
import com.iptv.app.data.db.SeriesProgressEntity
import com.iptv.app.data.db.WatchlistEntity
import com.iptv.app.domain.model.ContentType
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Formato dos itens trocados com a conta (#48). Contrato com o portal
 * (`src/domain/sync.ts`): `p` perfil, `k` tipo, `i` chave do item, `u` hora da
 * alteração (ms), `x` removido, `d` dados.
 */
object SyncKinds {
    const val FAV = "fav"
    const val WATCH = "watch"
    const val MOVIE = "movie"
    const val EPISODE = "episode"
    const val SERIES = "series"
}

data class SyncItem(
    val profileKey: String,
    val kind: String,
    val itemKey: String,
    val updatedAt: Long,
    val deleted: Boolean,
    val data: JSONObject
) {
    fun toJson(): JSONObject = JSONObject()
        .put("p", profileKey).put("k", kind).put("i", itemKey)
        .put("u", updatedAt).put("x", deleted).put("d", data)

    companion object {
        fun fromJson(o: JSONObject) = SyncItem(
            profileKey = o.getString("p"),
            kind = o.getString("k"),
            itemKey = o.getString("i"),
            updatedAt = o.getLong("u"),
            deleted = o.optBoolean("x", false),
            data = o.optJSONObject("d") ?: JSONObject()
        )
    }
}

object SyncCodec {

    /**
     * Identidade do perfil entre aparelhos: mesma lista (servidor + usuário) e
     * mesmo nome. Os números de canais e filmes só batem na mesma lista, então
     * listas diferentes nunca se misturam. A conta guarda só este hash.
     */
    fun profileKey(host: String, username: String, profileName: String): String {
        val normalizedHost = host.trim().lowercase().trimEnd('/')
            .removePrefix("http://").removePrefix("https://")
        val raw = "$normalizedHost|${username.trim()}|${profileName.trim().lowercase()}"
        return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    fun favKey(type: ContentType, id: Int) = "${type.name}:$id"

    /** "LIVE:42" → (LIVE, 42); null se não reconhecer. */
    fun parseFavKey(key: String): Pair<ContentType, Int>? {
        val type = runCatching { ContentType.valueOf(key.substringBefore(':')) }.getOrNull() ?: return null
        val id = key.substringAfter(':', "").toIntOrNull() ?: return null
        return type to id
    }

    // ── Linha local → dados ──────────────────────────────────────

    fun encode(e: FavoriteEntity) = listData(e.name, e.logoUrl, e.categoryId, e.containerExtension)
    fun encode(e: WatchlistEntity) = listData(e.name, e.logoUrl, e.categoryId, e.containerExtension)

    private fun listData(name: String, logo: String?, category: String?, ext: String?) = JSONObject()
        .put("n", name).putOpt("l", logo).putOpt("c", category).putOpt("e", ext)

    fun encode(e: MovieProgressEntity) = JSONObject()
        .put("n", e.title).putOpt("l", e.posterUrl).putOpt("e", e.containerExtension).putOpt("c", e.categoryId)
        .put("pos", e.positionMs).put("dur", e.durationMs).put("w", e.watched)

    fun encode(e: EpisodeProgressEntity) = JSONObject()
        .put("s", e.seriesId).put("sn", e.seasonNumber).put("en", e.episodeNum)
        .put("pos", e.positionMs).put("dur", e.durationMs).put("w", e.watched)

    fun encode(e: SeriesProgressEntity) = JSONObject()
        .put("n", e.title).putOpt("l", e.coverUrl)
        .put("le", e.lastEpisodeId).put("ls", e.lastSeasonNumber).put("ln", e.lastEpisodeNum)

    // ── Dados → linha local ──────────────────────────────────────

    private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).ifEmpty { null }

    fun favorite(profileId: String, type: ContentType, id: Int, u: Long, d: JSONObject) = FavoriteEntity(
        profileId = profileId, type = type, itemId = id, name = d.optString("n"),
        logoUrl = d.str("l"), categoryId = d.str("c"), containerExtension = d.str("e"), addedAt = u
    )

    fun watchlist(profileId: String, type: ContentType, id: Int, u: Long, d: JSONObject) = WatchlistEntity(
        profileId = profileId, type = type, itemId = id, name = d.optString("n"),
        logoUrl = d.str("l"), categoryId = d.str("c"), containerExtension = d.str("e"), addedAt = u
    )

    fun movie(profileId: String, id: Int, u: Long, d: JSONObject) = MovieProgressEntity(
        profileId = profileId, movieId = id, title = d.optString("n"), posterUrl = d.str("l"),
        containerExtension = d.str("e"), categoryId = d.str("c"),
        positionMs = d.optLong("pos"), durationMs = d.optLong("dur"), watched = d.optBoolean("w"), updatedAt = u
    )

    fun episode(profileId: String, id: String, u: Long, d: JSONObject) = EpisodeProgressEntity(
        profileId = profileId, episodeId = id, seriesId = d.optInt("s"),
        seasonNumber = d.optInt("sn"), episodeNum = d.optInt("en"),
        positionMs = d.optLong("pos"), durationMs = d.optLong("dur"), watched = d.optBoolean("w"), updatedAt = u
    )

    fun series(profileId: String, id: Int, u: Long, d: JSONObject) = SeriesProgressEntity(
        profileId = profileId, seriesId = id, title = d.optString("n"), coverUrl = d.str("l"),
        lastEpisodeId = d.optString("le"), lastSeasonNumber = d.optInt("ls"), lastEpisodeNum = d.optInt("ln"),
        updatedAt = u
    )
}
