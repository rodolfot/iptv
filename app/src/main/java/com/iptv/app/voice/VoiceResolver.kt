package com.iptv.app.voice

import com.iptv.app.data.cache.CatalogCacheRepository
import com.iptv.app.data.cache.ContentGuard
import com.iptv.app.data.cache.ContentRules
import com.iptv.app.data.db.CategoryCacheDao
import com.iptv.app.data.db.LiveCacheDao
import com.iptv.app.data.db.LiveChannelCacheEntity
import com.iptv.app.data.db.MovieCacheEntity
import com.iptv.app.domain.model.ContentType
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class VoiceOption(val label: String, val args: PlayerArgs)

sealed interface VoiceResult {
    data class Play(val args: PlayerArgs) : VoiceResult

    /** Mais de um parecido: o usuário escolhe na tela. */
    data class Choose(val options: List<VoiceOption>) : VoiceResult
    data class Home(val request: HomeRequest) : VoiceResult
    data class NotFound(val text: String) : VoiceResult
}

/** Destino dentro da Home, pedido por voz ou deep link. */
data class HomeRequest(val tab: String, val categoryId: String? = null, val query: String? = null)

/** Acha no catálogo o canal, filme ou categoria falado, respeitando o controle parental. */
class VoiceResolver @Inject constructor(
    private val catalog: CatalogCacheRepository,
    private val live: LiveCacheDao,
    private val categories: CategoryCacheDao,
    private val guard: ContentGuard
) {
    suspend fun channelNumber(number: Int): VoiceResult {
        // Canal adulto entra aqui de propósito: quem abre pede o PIN.
        val found = live.getByNum(number)
        return pick(found.map { it.option() }, number.toString())
    }

    suspend fun open(query: String, type: ContentType? = null): VoiceResult = withContext(Dispatchers.Default) {
        val q = NameMatcher.Query(query)
        val rules = guard.rules()
        val scored = mutableListOf<Pair<Int, VoiceOption>>()
        if (type == null || type == ContentType.LIVE) {
            live.getAll().forEach { ch ->
                val s = NameMatcher.score(q, ch.name)
                if (s > 0 && rules.isVisible(ContentType.LIVE, ch.categoryId)) scored += s to ch.option()
            }
        }
        if (type == null || type == ContentType.MOVIE) {
            catalog.searchMovies(query).forEach { m ->
                val s = NameMatcher.score(q, m.name)
                if (s > 0 && rules.isVisible(ContentType.MOVIE, m.categoryId)) scored += s to m.option()
            }
        }
        val best = scored.maxOfOrNull { it.first }
        if (best == null) {
            // Série abre pelos episódios: leva para a Busca com o nome falado.
            val hasSeries = type != ContentType.LIVE && type != ContentType.MOVIE &&
                catalog.searchSeries(query).any { rules.isVisible(ContentType.SERIES, it.categoryId) }
            return@withContext if (hasSeries) VoiceResult.Home(HomeRequest("search", query = query))
            else VoiceResult.NotFound(query)
        }
        pick(scored.filter { it.first == best }.map { it.second }, query)
    }

    suspend fun category(name: String, type: ContentType? = null): VoiceResult {
        val q = NameMatcher.Query(name)
        val rules = guard.rules()
        val types = type?.let { listOf(it) } ?: ContentType.entries
        val best = types.flatMap { t -> categories.get(t).map { t to it } }
            .filter { (t, c) -> rules.isVisible(t, c.id) }
            .map { (t, c) -> Triple(NameMatcher.score(q, c.name), t, c) }
            .filter { it.first > 0 }
            // Empate: Ao Vivo, depois Filmes, depois Séries (ordem do enum).
            .maxByOrNull { it.first } ?: return VoiceResult.NotFound(name)
        return VoiceResult.Home(HomeRequest(tabOf(best.second), categoryId = best.third.id))
    }

    private fun pick(options: List<VoiceOption>, text: String): VoiceResult = when (options.size) {
        0 -> VoiceResult.NotFound(text)
        1 -> VoiceResult.Play(options.first().args)
        else -> VoiceResult.Choose(options.take(MAX_OPTIONS))
    }

    private fun LiveChannelCacheEntity.option() = VoiceOption(
        label = num?.let { "$it · $name" } ?: name,
        args = PlayerArgs(
            kind = PlayerKind.LIVE,
            streamId = streamId,
            title = name,
            containerExtension = null,
            categoryId = categoryId
        )
    )

    private fun MovieCacheEntity.option() = VoiceOption(
        label = name,
        args = PlayerArgs(
            kind = PlayerKind.MOVIE,
            streamId = streamId,
            title = name,
            containerExtension = containerExtension,
            posterUrl = posterUrl,
            categoryId = categoryId
        )
    )

    companion object {
        private const val MAX_OPTIONS = 8

        fun tabOf(type: ContentType): String = when (type) {
            ContentType.LIVE -> "live"
            ContentType.MOVIE -> "movies"
            ContentType.SERIES -> "series"
        }
    }
}
