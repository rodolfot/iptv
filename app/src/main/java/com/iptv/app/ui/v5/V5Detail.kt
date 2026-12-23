package com.iptv.app.ui.v5

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.iptv.app.R
import com.iptv.app.domain.model.Episode
import com.iptv.app.ui.common.FormFactor
import com.iptv.app.ui.common.LocalSnackbar
import com.iptv.app.ui.common.rememberLiteMode
import com.iptv.app.ui.common.rememberTvDim
import com.iptv.app.ui.movies.MovieDetailViewModel
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import com.iptv.app.ui.series.SeriesDetailViewModel
import com.iptv.app.ui.theme.LocalAppPalette
import kotlinx.coroutines.delay

private const val NEW_EPISODE_WINDOW_MS = 7L * 24 * 3600 * 1000

/** Fundo do detalhe: imagem larga (ou capa no modo leve) sumindo no fundo da tela. */
@Composable
private fun DetailBackdrop(image: String?, phone: Boolean, height: Dp, content: @Composable BoxScope.() -> Unit) {
    val p = LocalAppPalette.current
    Box(Modifier.fillMaxWidth().height(height)) {
        V5Image(image, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to p.background, (if (phone) 0.25f else 0.45f) to p.background.copy(alpha = 0.82f), 1f to Color.Transparent)
            )
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to p.background)))
        content()
    }
}

@Composable
private fun MetaLine(parts: List<String>) {
    val p = LocalAppPalette.current
    if (parts.isEmpty()) return
    Text(parts.joinToString("  ·  "), color = p.textSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * Detalhe de série do modelo Novo: tela cheia com imagem de fundo, botão que
 * sabe onde o usuário parou, temporadas em abas e episódios com miniatura,
 * duração, progresso e selo "Novo". Mesmo ViewModel do Legado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V5SeriesDetail(
    seriesId: Int,
    title: String,
    coverUrl: String?,
    initialSeasonNumber: Int?,
    initialEpisodeId: String?,
    onBack: () -> Unit,
    onPlay: (PlayerArgs) -> Unit,
    vm: SeriesDetailViewModel = hiltViewModel()
) {
    val p = LocalAppPalette.current
    val dim = rememberTvDim()
    val phone = v5Compact()
    val lite = rememberLiteMode()
    val state by vm.state.collectAsState()
    val snackbar = LocalSnackbar.current
    val wlAdded = stringResource(R.string.snack_watchlist_added)
    val wlRemoved = stringResource(R.string.snack_watchlist_removed)
    val favAdded = stringResource(R.string.snack_favorite_added)
    val favRemoved = stringResource(R.string.snack_favorite_removed)
    LaunchedEffect(seriesId) { vm.load(seriesId, title, coverUrl) }
    BackHandler(onBack = onBack)

    var season by rememberSaveable(seriesId) { mutableStateOf(initialSeasonNumber) }
    val primaryFocus = remember { FocusRequester() }
    val episodeFocus = remember { FocusRequester() }
    val d = state
    LaunchedEffect(d != null) {
        if (d != null && !dim.useTouchUi) {
            delay(60)
            // Vindo do "Continuar", o foco vai direto ao episódio; senão, ao botão principal.
            runCatching { if (initialEpisodeId != null) episodeFocus.requestFocus() else primaryFocus.requestFocus() }
        }
    }

    if (d == null) {
        Column(Modifier.fillMaxSize()) {
            DetailBackdrop(coverUrl, phone, if (phone) 220.dp else 300.dp) {
                Text(title, color = p.text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = dim.ScreenPadding))
            }
        }
        return
    }

    val seasons = d.seasons
    val selected = season?.takeIf { s -> seasons.any { it.seasonNumber == s } }
        ?: d.resume?.episode?.seasonNumber
        ?: seasons.firstOrNull { (d.episodesBySeason[it.seasonNumber]?.isNotEmpty()) == true }?.seasonNumber
        ?: seasons.firstOrNull()?.seasonNumber
    val episodes = selected?.let { d.episodesBySeason[it] }.orEmpty()
    val info = d.info
    val cover = rememberArtwork(d.coverUrl ?: info?.cover?.takeIf { it.isNotBlank() }, "s" + d.seriesId) { series(d.title, info?.releaseDate?.take(4)) }
    val image = if (lite) cover else info?.backdropPath?.firstOrNull { it.isNotBlank() } ?: cover
    val now = System.currentTimeMillis()
    // A mesma imagem em vários episódios é a "sem foto" do provedor: trata como sem imagem.
    val placeholderPosters = remember(d.episodesBySeason) {
        d.episodesBySeason.values.flatten().mapNotNull { it.poster }.groupingBy { it }.eachCount().filterValues { it >= 2 }.keys
    }
    val allPosters = remember(d.episodesBySeason) { d.episodesBySeason.values.flatten().mapNotNull { it.poster?.takeIf(String::isNotBlank) } }
    val noEpisodeImages = rememberSharedPlaceholder("s" + d.seriesId, allPosters)
    // Títulos genéricos do provedor ("S01E03", "Episódio 3") viram o nome real do episódio.
    val needNames = remember(d.episodesBySeason) {
        d.episodesBySeason.values.flatten().any { ArtworkResolver.isGenericEpisodeTitle(it.title, d.title) }
    }
    val realNames = rememberEpisodeNames("s" + d.seriesId, d.title, needNames)
    fun ep(e: Episode): Episode {
        val name = realNames["${e.seasonNumber}:${e.episodeNum}"]
            ?.takeIf { ArtworkResolver.isGenericEpisodeTitle(e.title, d.title) }
        val poster = if (e.poster != null && (noEpisodeImages || e.poster in placeholderPosters)) null else e.poster
        return if (name == null && poster == e.poster) e else e.copy(title = name ?: e.title, poster = poster)
    }

    fun play(e: Episode, startMs: Long = 0L) = onPlay(
        PlayerArgs(
            kind = PlayerKind.EPISODE,
            streamId = e.id.toIntOrNull() ?: 0,
            title = ep(e).title,
            containerExtension = e.containerExtension,
            seriesId = e.seriesId,
            seasonNumber = e.seasonNumber,
            episodeId = e.id,
            startPositionMs = startMs
        )
    )

    val firstEpisode = seasons.asSequence().mapNotNull { d.episodesBySeason[it.seasonNumber]?.firstOrNull() }.firstOrNull()
    val resume = d.resume
    val primaryText = when {
        resume != null && resume.positionMs > 0 -> {
            val dur = (resume.episode.durationSecs ?: 0) * 1000L
            val left = if (dur > resume.positionMs) v5Duration(dur - resume.positionMs) else null
            if (left != null) stringResource(R.string.v5_continue_ep_left, resume.episode.seasonNumber, resume.episode.episodeNum, stringResource(R.string.v5_left, left))
            else stringResource(R.string.v5_continue_ep, resume.episode.seasonNumber, resume.episode.episodeNum)
        }
        resume != null -> stringResource(R.string.v5_watch_ep, resume.episode.seasonNumber, resume.episode.episodeNum)
        firstEpisode != null -> stringResource(R.string.v5_watch_ep, firstEpisode.seasonNumber, firstEpisode.episodeNum)
        else -> null
    }

    val listState = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            DetailBackdrop(image, phone, if (phone) 260.dp else 340.dp) {
                V5IconButton(
                    Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack,
                    Modifier.align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .padding(dim.ScreenPadding, 12.dp)
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = dim.ScreenPadding)
                        .fillMaxWidth(if (phone) 0.95f else 0.55f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val hasNew = d.episodesBySeason.values.flatten().any { (it.addedAtMs ?: 0) > now - NEW_EPISODE_WINDOW_MS }
                    if (hasNew) V5Badge(stringResource(R.string.v5_new_episode))
                    Text(
                        d.title, color = p.text,
                        style = (if (phone) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge).copy(fontWeight = FontWeight.Bold),
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    MetaLine(
                        listOfNotNull(
                            info?.releaseDate?.take(4)?.takeIf { it.isNotBlank() },
                            info?.genre?.takeIf { it.isNotBlank() }?.split(',', '/')?.take(2)?.joinToString(", ") { it.trim() },
                            info?.rating?.takeIf { it.isNotBlank() && it != "0" }?.let { "★ $it" },
                            when (seasons.size) {
                                0 -> null
                                1 -> stringResource(R.string.v5_one_season)
                                else -> stringResource(R.string.v5_seasons_count, seasons.size)
                            }
                        )
                    )
                    if (!info?.plot.isNullOrBlank()) {
                        Text(info?.plot.orEmpty(), color = p.text.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, maxLines = if (phone) 4 else 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        item {
            FlowRow(
                Modifier.padding(horizontal = dim.ScreenPadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (primaryText != null) {
                    V5Button(
                        primaryText,
                        onClick = {
                            when {
                                resume != null -> { season = resume.episode.seasonNumber; play(resume.episode, resume.positionMs) }
                                firstEpisode != null -> { season = firstEpisode.seasonNumber; play(firstEpisode) }
                            }
                        },
                        modifier = Modifier.focusRequester(primaryFocus),
                        icon = Icons.Filled.PlayArrow
                    )
                }
                V5Button(
                    stringResource(if (d.isInWatchlist) R.string.v5_in_list else R.string.v5_my_list),
                    onClick = {
                        snackbar?.show(if (d.isInWatchlist) wlRemoved else wlAdded)
                        vm.toggleWatchlist()
                    },
                    icon = if (d.isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                    primary = false
                )
                V5Button(
                    stringResource(R.string.v5_favorited),
                    onClick = {
                        snackbar?.show(if (d.isFavorite) favRemoved else favAdded)
                        vm.toggleFavorite()
                    },
                    icon = if (d.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    primary = false
                )
            }
        }
        if (seasons.size > 1) item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = dim.ScreenPadding, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(seasons, key = { it.seasonNumber }) { s ->
                    V5Pill(
                        stringResource(R.string.v5_season_n, s.seasonNumber),
                        selected = s.seasonNumber == selected,
                        onClick = { season = s.seasonNumber }
                    )
                }
            }
        }
        if (episodes.isEmpty()) item {
            Text(stringResource(R.string.v5_no_episodes), color = p.textSecondary, modifier = Modifier.padding(horizontal = dim.ScreenPadding, vertical = 16.dp))
        } else if (phone) {
            items(episodes, key = { it.id }) { e ->
                EpisodeRowPhone(
                    ep(e), d.episodePercents[e.id], e.id in d.watchedEpisodes,
                    isNew = (e.addedAtMs ?: 0) > now - NEW_EPISODE_WINDOW_MS,
                    seriesTitle = d.title,
                    fallbackImage = cover,
                    onClick = { play(e) }
                )
            }
        } else item {
            val focusIndex = episodes.indexOfFirst { it.id == (initialEpisodeId ?: resume?.episode?.id) }.coerceAtLeast(0)
            val rowState = rememberLazyListState(initialFirstVisibleItemIndex = focusIndex)
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = dim.ScreenPadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(episodes.size, key = { episodes[it].id }) { i ->
                    val e = episodes[i]
                    EpisodeCard(
                        ep(e), d.episodePercents[e.id], e.id in d.watchedEpisodes,
                        isNew = (e.addedAtMs ?: 0) > now - NEW_EPISODE_WINDOW_MS,
                        seriesTitle = d.title,
                        fallbackImage = cover,
                        modifier = if (i == focusIndex) Modifier.focusRequester(episodeFocus) else Modifier,
                        onClick = { play(e) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeCard(
    e: Episode,
    percent: Int?,
    watched: Boolean,
    isNew: Boolean,
    seriesTitle: String,
    fallbackImage: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalAppPalette.current
    val w = 250.dp
    val thumb = rememberArtwork(e.poster, "e" + e.id) { episode(seriesTitle, e.seasonNumber, e.episodeNum, e.id, e.containerExtension) } ?: fallbackImage
    Column(Modifier.width(w), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        V5Card(onClick = onClick, modifier = modifier.fillMaxWidth().height(w * 9 / 16)) {
            V5Image(thumb, Modifier.fillMaxSize(), fallback = "E${e.episodeNum}")
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
            Row(Modifier.align(Alignment.TopStart).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isNew) V5Badge(stringResource(R.string.v5_new))
            }
            if (watched) Icon(Icons.Filled.CheckCircle, stringResource(R.string.v5_watched), tint = p.primary, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp))
            e.durationSecs?.takeIf { it > 0 }?.let {
                Text(v5Duration(it * 1000L), color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp))
            }
            if (percent != null && percent > 0) V5Progress(percent, Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp, vertical = 4.dp), height = 3.dp)
        }
        Text("${e.episodeNum}. ${e.title}", color = p.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!e.plot.isNullOrBlank()) {
            Text(e.plot, color = p.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EpisodeRowPhone(
    e: Episode,
    percent: Int?,
    watched: Boolean,
    isNew: Boolean,
    seriesTitle: String,
    fallbackImage: String?,
    onClick: () -> Unit
) {
    val p = LocalAppPalette.current
    val dim = rememberTvDim()
    val thumb = rememberArtwork(e.poster, "e" + e.id) { episode(seriesTitle, e.seasonNumber, e.episodeNum, e.id, e.containerExtension) } ?: fallbackImage
    V5Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = dim.ScreenPadding, vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(140.dp).height(79.dp)) {
                V5Image(thumb, Modifier.fillMaxSize(), fallback = "E${e.episodeNum}")
                if (percent != null && percent > 0) V5Progress(percent, Modifier.align(Alignment.BottomCenter).padding(4.dp), height = 3.dp)
                if (watched) Icon(Icons.Filled.CheckCircle, null, tint = p.primary, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp))
            }
            Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (isNew) V5Badge(stringResource(R.string.v5_new))
                    e.durationSecs?.takeIf { it > 0 }?.let { Text(v5Duration(it * 1000L), color = p.textSecondary, style = MaterialTheme.typography.labelSmall) }
                }
                Text("${e.episodeNum}. ${e.title}", color = p.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!e.plot.isNullOrBlank()) Text(e.plot, color = p.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Detalhe de filme do modelo Novo: tela cheia com imagem de fundo, ficha,
 * "Continuar · faltam N min" ou "Assistir", começar do início, lista e
 * favorito. Mesmo ViewModel do Legado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V5MovieDetail(
    args: PlayerArgs,
    onPlay: (PlayerArgs) -> Unit,
    onBack: () -> Unit,
    vm: MovieDetailViewModel = hiltViewModel()
) {
    val p = LocalAppPalette.current
    val dim = rememberTvDim()
    val phone = v5Compact()
    val lite = rememberLiteMode()
    val state by vm.state.collectAsState()
    val snackbar = LocalSnackbar.current
    val wlAdded = stringResource(R.string.snack_watchlist_added)
    val wlRemoved = stringResource(R.string.snack_watchlist_removed)
    val favAdded = stringResource(R.string.snack_favorite_added)
    val favRemoved = stringResource(R.string.snack_favorite_removed)
    LaunchedEffect(args.streamId) { vm.load(args.streamId) }
    BackHandler(onBack = onBack)
    val primaryFocus = remember { FocusRequester() }
    LaunchedEffect(state.info != null || state.error != null) {
        if (!dim.useTouchUi) { delay(60); runCatching { primaryFocus.requestFocus() } }
    }
    val info = state.info
    val poster = rememberArtwork(args.posterUrl ?: info?.movieImage?.takeIf { it.isNotBlank() }, "m" + args.streamId) {
        movie(args.title, info?.releasedate?.take(4), args.streamId, args.containerExtension)
    }
    val image = if (lite) poster else info?.backdropPath?.firstOrNull { it.isNotBlank() } ?: poster
    val durMs = info?.durationSecs?.toLongOrNull()?.times(1000) ?: 0L

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            DetailBackdrop(image, phone, if (phone) 260.dp else 360.dp) {
                V5IconButton(
                    Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack,
                    Modifier.align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .padding(dim.ScreenPadding, 12.dp)
                )
                Column(
                    Modifier.align(Alignment.BottomStart).padding(horizontal = dim.ScreenPadding).fillMaxWidth(if (phone) 0.95f else 0.55f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        args.title, color = p.text,
                        style = (if (phone) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge).copy(fontWeight = FontWeight.Bold),
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    MetaLine(
                        listOfNotNull(
                            info?.releasedate?.take(4)?.takeIf { it.isNotBlank() },
                            info?.genre?.takeIf { it.isNotBlank() }?.split(',', '/')?.take(2)?.joinToString(", ") { it.trim() },
                            durMs.takeIf { it > 0 }?.let { v5Duration(it) },
                            info?.rating?.takeIf { it.isNotBlank() && it != "0" }?.let { "★ $it" }
                        )
                    )
                    if (!info?.plot.isNullOrBlank()) {
                        Text(info?.plot.orEmpty(), color = p.text.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, maxLines = if (phone) 5 else 4, overflow = TextOverflow.Ellipsis)
                    }
                    if (state.resumeMs > 0 && durMs > 0) V5Progress(((state.resumeMs * 100) / durMs).toInt(), Modifier.width(240.dp))
                }
            }
        }
        item {
            FlowRow(
                Modifier.padding(horizontal = dim.ScreenPadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.resumeMs > 0) {
                    val left = if (durMs > state.resumeMs) v5Duration(durMs - state.resumeMs) else null
                    V5Button(
                        stringResource(R.string.v5_continue) + (left?.let { " · " + stringResource(R.string.v5_left, it) } ?: ""),
                        onClick = { onPlay(args.copy(startPositionMs = state.resumeMs)) },
                        modifier = Modifier.focusRequester(primaryFocus),
                        icon = Icons.Filled.PlayArrow
                    )
                    V5Button(stringResource(R.string.movie_restart), onClick = { onPlay(args.copy(startPositionMs = 0L)) }, icon = Icons.Filled.Replay, primary = false)
                } else {
                    V5Button(
                        stringResource(R.string.v5_watch),
                        onClick = { onPlay(args) },
                        modifier = Modifier.focusRequester(primaryFocus),
                        icon = Icons.Filled.PlayArrow
                    )
                }
                V5Button(
                    stringResource(if (state.isInWatchlist) R.string.v5_in_list else R.string.v5_my_list),
                    onClick = {
                        snackbar?.show(if (state.isInWatchlist) wlRemoved else wlAdded)
                        vm.toggleWatchlist(args)
                    },
                    icon = if (state.isInWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                    primary = false
                )
                V5Button(
                    stringResource(R.string.v5_favorited),
                    onClick = {
                        snackbar?.show(if (state.isFavorite) favRemoved else favAdded)
                        vm.toggleFavorite(args)
                    },
                    icon = if (state.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    primary = false
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = dim.ScreenPadding).fillMaxWidth(if (phone) 1f else 0.7f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                info?.cast?.takeIf { it.isNotBlank() }?.let { Text(stringResource(R.string.v5_cast, it), color = p.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                info?.director?.takeIf { it.isNotBlank() }?.let { Text(stringResource(R.string.v5_director, it), color = p.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                if (state.error != null && info == null) Text(stringResource(R.string.v5_loading_error), color = p.textSecondary)
                Spacer(Modifier.height(8.dp))
                // Banner da versão gratuita (#29) — some no Premium.
                com.iptv.app.ads.AdBanner(placement = com.iptv.app.ads.AdPlacement.DETAIL)
            }
        }
    }
}

