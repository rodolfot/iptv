package com.iptv.app.ui.v5

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.app.data.api.XtreamRepository
import com.iptv.app.data.db.EpisodeProgressDao
import com.iptv.app.data.db.FavoriteDao
import com.iptv.app.data.db.LiveCacheDao
import com.iptv.app.data.db.LiveHistoryDao
import com.iptv.app.data.db.WatchlistDao
import com.iptv.app.data.epg.EpgRepository
import com.iptv.app.data.prefs.CurrentProfile
import com.iptv.app.data.prefs.SettingsStore
import com.iptv.app.domain.model.ContentType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Canal da fileira "Ao vivo agora", com o programa da hora quando há guia. */
data class V5LiveNow(
    val channelId: Int,
    val name: String,
    val logoUrl: String?,
    val categoryId: String?,
    val show: String? = null,
    val startMs: Long = 0,
    val stopMs: Long = 0
) {
    fun percent(now: Long): Int? =
        if (stopMs > startMs && now in startMs..stopMs) (((now - startMs) * 100) / (stopMs - startMs)).toInt() else null
}

/** Detalhes extras do destaque (imagem de fundo, sinopse, ano, gênero). */
data class V5HeroInfo(
    val backdrop: String? = null,
    val plot: String? = null,
    val year: String? = null,
    val genre: String? = null,
    val rating: String? = null
)

/** Item da lista pessoal (favoritos + assistir depois) de filmes e séries. */
data class V5ListItem(val type: ContentType, val id: Int, val name: String, val imageUrl: String?, val categoryId: String?, val ext: String?)

/**
 * Dados do Início do modelo Novo que o "Continuar assistindo" do Legado não
 * tem: canais ao vivo com o programa da hora, a lista pessoal e os detalhes do
 * destaque. O "Continuar assistindo" em si vem do ContinueWatchingViewModel,
 * com os mesmos filtros (conteúdo adulto, perfil) do Legado.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class V5HomeViewModel @Inject constructor(
    private val liveHistoryDao: LiveHistoryDao,
    private val favoriteDao: FavoriteDao,
    private val watchlistDao: WatchlistDao,
    private val liveCache: LiveCacheDao,
    private val episodeProgressDao: EpisodeProgressDao,
    private val epg: EpgRepository,
    private val xtream: XtreamRepository,
    private val currentProfile: CurrentProfile,
    private val guard: com.iptv.app.data.cache.ContentGuard,
    drivingMonitor: com.iptv.app.car.DrivingMonitor,
    settings: SettingsStore
) : ViewModel() {
    /** Modo carro: em movimento com "só áudio ao dirigir" ligado. */
    val drivingLocked: StateFlow<Boolean> = settings.flow
        .map { it.drivingAudioOnly }
        .distinctUntilChanged()
        .flatMapLatest { on -> if (on) drivingMonitor.isMoving() else kotlinx.coroutines.flow.flowOf(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val profileId = settings.flow.map { currentProfile.id() }.distinctUntilChanged()

    private val _liveNow = MutableStateFlow<List<V5LiveNow>>(emptyList())
    val liveNow: StateFlow<List<V5LiveNow>> = _liveNow.asStateFlow()

    /** Favoritos e "assistir depois" de filmes e séries, sem repetir. */
    val myList: StateFlow<List<V5ListItem>> = profileId.flatMapLatest { pid ->
        combine(favoriteDao.observeAll(pid), watchlistDao.observeAll(pid)) { fav, wl ->
            (fav.map { V5ListItem(it.type, it.itemId, it.name, it.logoUrl, it.categoryId, it.containerExtension) to it.addedAt } +
                wl.map { V5ListItem(it.type, it.itemId, it.name, it.logoUrl, it.categoryId, it.containerExtension) to it.addedAt })
                .filter { it.first.type != ContentType.LIVE }
                .sortedByDescending { it.second }
                .map { it.first }
                .distinctBy { it.type to it.id }
                .take(20)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Canais favoritos (para o modo carro e a fileira ao vivo). */
    val favoriteChannels: StateFlow<List<V5LiveNow>> = profileId.flatMapLatest { pid ->
        favoriteDao.observeByType(pid, ContentType.LIVE).map { list ->
            val rules = runCatching { guard.rules() }.getOrNull()
            list.filter { rules?.isVisible(ContentType.LIVE, it.categoryId) != false }
                .map { V5LiveNow(it.itemId, it.name, it.logoUrl, it.categoryId) }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // Ao vivo agora: favoritos primeiro, depois os assistidos por último;
        // o programa da hora é relido a cada minuto.
        viewModelScope.launch {
            profileId.flatMapLatest { pid ->
                combine(
                    favoriteDao.observeByType(pid, ContentType.LIVE),
                    liveHistoryDao.observeRecent(pid, limit = 15)
                ) { fav, recent ->
                    (fav.map { V5LiveNow(it.itemId, it.name, it.logoUrl, it.categoryId) } +
                        recent.map { V5LiveNow(it.channelId, it.name, it.logoUrl, it.categoryId) })
                        .distinctBy { it.channelId }
                        .take(12)
                }
            }.collect { raw ->
                // Adulto trancado e o que o perfil infantil não libera ficam de fora.
                val rules = runCatching { guard.rules() }.getOrNull()
                val base = if (rules == null) raw else raw.filter { rules.isVisible(ContentType.LIVE, it.categoryId) }
                _liveNow.value = base
                fillEpg(base)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(60_000)
                fillEpg(_liveNow.value)
            }
        }
    }

    private suspend fun fillEpg(base: List<V5LiveNow>) {
        if (base.isEmpty()) return
        val epgIds = base.associate { it.channelId to runCatching { liveCache.getById(it.channelId)?.epgChannelId }.getOrNull() }
        val ids = epgIds.values.filterNotNull().filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return
        val now = runCatching { epg.currentForChannels(ids) }.getOrDefault(emptyMap())
        val filled = base.map { ch ->
            val prog = epgIds[ch.channelId]?.let { now[it] }
            if (prog == null) ch else ch.copy(show = prog.title, startMs = prog.startMs, stopMs = prog.stopMs)
        }
        // Só aplica se a lista base ainda é a mesma (o perfil pode ter mudado).
        if (_liveNow.value.map { it.channelId } == filled.map { it.channelId }) _liveNow.value = filled
    }

    /** Progresso do último episódio da série: percentual e tempo que falta. */
    suspend fun episodeProgress(episodeId: String): Pair<Int, Long>? {
        val ep = episodeProgressDao.getById(currentProfile.id(), episodeId) ?: return null
        if (ep.durationMs <= 0L) return null
        if (ep.watched) return 100 to 0L
        return ((ep.positionMs * 100L) / ep.durationMs).toInt().coerceIn(0, 100) to (ep.durationMs - ep.positionMs)
    }

    suspend fun seriesHero(seriesId: Int): V5HeroInfo? = runCatching {
        val info = xtream.seriesInfo(seriesId).info ?: return null
        V5HeroInfo(
            backdrop = info.backdropPath?.firstOrNull { it.isNotBlank() },
            plot = info.plot,
            year = info.releaseDate?.take(4),
            genre = info.genre?.split(',', '/')?.firstOrNull()?.trim(),
            rating = info.rating
        )
    }.getOrNull()

    suspend fun movieHero(movieId: Int): V5HeroInfo? = runCatching {
        val info = xtream.vodInfo(movieId).info ?: return null
        V5HeroInfo(
            backdrop = info.backdropPath?.firstOrNull { it.isNotBlank() },
            plot = info.plot,
            year = info.releasedate?.take(4),
            genre = info.genre?.split(',', '/')?.firstOrNull()?.trim(),
            rating = info.rating
        )
    }.getOrNull()

    /** Primeiro programa conhecido do canal agora (para o modo carro). */
    suspend fun nowFor(channelId: Int): V5LiveNow? {
        val ch = liveCache.getById(channelId) ?: return null
        val id = ch.epgChannelId?.takeIf { it.isNotBlank() } ?: return V5LiveNow(ch.streamId, ch.name, ch.logoUrl, ch.categoryId)
        val prog = runCatching { epg.currentForChannels(listOf(id))[id] }.getOrNull()
        return V5LiveNow(ch.streamId, ch.name, ch.logoUrl, ch.categoryId, prog?.title, prog?.startMs ?: 0, prog?.stopMs ?: 0)
    }
}
