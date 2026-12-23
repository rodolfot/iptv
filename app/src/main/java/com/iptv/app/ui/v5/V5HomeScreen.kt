package com.iptv.app.ui.v5

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.iptv.app.R
import com.iptv.app.data.db.MovieProgressEntity
import com.iptv.app.data.db.SeriesProgressEntity
import com.iptv.app.domain.model.ContentType
import com.iptv.app.ui.common.FormFactor
import com.iptv.app.ui.common.rememberLiteMode
import com.iptv.app.ui.common.rememberTvDim
import com.iptv.app.ui.continueWatching.ContinueWatchingViewModel
import com.iptv.app.ui.home.SeriesOpenArgs
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import com.iptv.app.ui.theme.LocalAppPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Um item de "Continuar assistindo": série (último episódio) ou filme. */
private sealed interface V5Continue {
    val updatedAt: Long
    data class Series(val e: SeriesProgressEntity) : V5Continue { override val updatedAt get() = e.updatedAt }
    data class Movie(val e: MovieProgressEntity) : V5Continue { override val updatedAt get() = e.updatedAt }
}

/**
 * Início do modelo Novo: destaque grande com o que o usuário estava vendo,
 * "Continuar assistindo" com barra de progresso, "Ao vivo agora" com o
 * programa da hora e a lista pessoal. Sem nada assistido, o destaque vira
 * as boas-vindas com atalhos para Ao Vivo, Filmes e Séries.
 */
@Composable
fun V5HomeScreen(
    onPlay: (PlayerArgs) -> Unit,
    onOpenMovie: (PlayerArgs) -> Unit,
    onOpenSeries: (SeriesOpenArgs) -> Unit,
    onNavigate: (String) -> Unit,
    cw: ContinueWatchingViewModel = hiltViewModel(),
    vm: V5HomeViewModel = hiltViewModel()
) {
    val p = LocalAppPalette.current
    val dim = rememberTvDim()
    val phone = dim.formFactor == FormFactor.Phone
    val lite = rememberLiteMode()
    val series by cw.series.collectAsState()
    val movies by cw.movies.collectAsState()
    val loaded by cw.loaded.collectAsState()
    val liveNow by vm.liveNow.collectAsState()
    val myList by vm.myList.collectAsState()
    val scope = rememberCoroutineScope()

    val continuing = remember(series, movies) {
        (series.map { V5Continue.Series(it) } + movies.map { V5Continue.Movie(it) })
            .sortedByDescending { it.updatedAt }
    }
    val hero = continuing.firstOrNull()

    // Relógio para a barra de progresso dos programas ao vivo.
    var now by remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    val heroFocus = remember { FocusRequester() }
    // Foco no botão principal do destaque (também depois de fechar o aviso do novo visual).
    val notice by LayoutStore.noticePending.collectAsState()
    LaunchedEffect(loaded, hero != null, notice) {
        if (loaded && !notice && !dim.useTouchUi) { delay(80); runCatching { heroFocus.requestFocus() } }
    }

    val pad = dim.ScreenPadding
    val cardW: Dp = if (phone) 180.dp else 220.dp

    // Destaque cabe na área visível (celular/tablet deitado tem pouca altura): sobra
    // uma faixa para a primeira fileira aparecer embaixo.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    // Tablet em pé: destaque no formato do celular (texto largo, imagem de fundo).
    val heroPhone = phone || maxWidth < 700.dp
    val heroH = (maxHeight - 56.dp).coerceIn(190.dp, if (phone) 240.dp else 300.dp)
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (phone) 16.dp else 20.dp)
    ) {
        if (!loaded) {
            Box(Modifier.fillMaxWidth().height(heroH).padding(horizontal = pad).clip(RoundedCornerShape(16.dp)).background(p.surface))
            return@Column
        }

        // ---------- Destaque ----------
        when (hero) {
            is V5Continue.Series -> {
                val e = hero.e
                val info by produceState<V5HeroInfo?>(null, e.seriesId, lite) { value = vm.seriesHero(e.seriesId) }
                val prog by produceState<Pair<Int, Long>?>(null, e.lastEpisodeId) { value = vm.episodeProgress(e.lastEpisodeId) }
                val finished = prog?.first == 100
                val cover = rememberArtwork(e.coverUrl, "s" + e.seriesId) { series(e.title, info?.year) }
                V5Hero(
                    title = e.title,
                    kicker = stringResource(R.string.v5_series) + " · " + stringResource(R.string.v5_ep_short, e.lastSeasonNumber, e.lastEpisodeNum),
                    meta = listOfNotNull(info?.year, info?.genre, info?.rating?.takeIf { it.isNotBlank() && it != "0" }?.let { "★ $it" }),
                    synopsis = info?.plot,
                    image = if (lite) cover else info?.backdrop ?: cover,
                    imageIsBackdrop = !lite && info?.backdrop != null,
                    percent = prog?.first?.takeIf { !finished },
                    primaryText = if (finished) stringResource(R.string.v5_continue)
                        else stringResource(R.string.v5_continue_ep, e.lastSeasonNumber, e.lastEpisodeNum),
                    onPrimary = { scope.launch { onPlay(cw.resolveNextEpisode(e)) } },
                    secondaryText = stringResource(R.string.v5_episodes),
                    secondaryIcon = Icons.AutoMirrored.Filled.List,
                    onSecondary = { onOpenSeries(SeriesOpenArgs(e.seriesId, e.title, e.coverUrl, e.lastSeasonNumber, e.lastEpisodeId)) },
                    focus = heroFocus,
                    phone = heroPhone,
                    height = heroH,
                    pad = pad
                )
            }
            is V5Continue.Movie -> {
                val e = hero.e
                val info by produceState<V5HeroInfo?>(null, e.movieId, lite) { value = vm.movieHero(e.movieId) }
                val pct = if (e.durationMs > 0) ((e.positionMs * 100) / e.durationMs).toInt() else 0
                val poster = rememberArtwork(e.posterUrl, "m" + e.movieId) { movie(e.title, info?.year, e.movieId, e.containerExtension) }
                val args = PlayerArgs(
                    kind = PlayerKind.MOVIE, streamId = e.movieId, title = e.title,
                    containerExtension = e.containerExtension, posterUrl = e.posterUrl, categoryId = e.categoryId
                )
                V5Hero(
                    title = e.title,
                    kicker = stringResource(R.string.v5_movie) + (v5Remaining(e.positionMs, e.durationMs)?.let { " · " + stringResource(R.string.v5_left, it) } ?: ""),
                    meta = listOfNotNull(info?.year, info?.genre, info?.rating?.takeIf { it.isNotBlank() && it != "0" }?.let { "★ $it" }),
                    synopsis = info?.plot,
                    image = if (lite) poster else info?.backdrop ?: poster,
                    imageIsBackdrop = !lite && info?.backdrop != null,
                    percent = pct,
                    primaryText = stringResource(R.string.v5_continue),
                    onPrimary = { onPlay(args.copy(startPositionMs = e.positionMs)) },
                    secondaryText = stringResource(R.string.v5_details),
                    secondaryIcon = Icons.Filled.Info,
                    onSecondary = { onOpenMovie(args) },
                    focus = heroFocus,
                    phone = heroPhone,
                    height = heroH,
                    pad = pad
                )
            }
            null -> V5Welcome(onNavigate, heroFocus, heroPhone, heroH, pad)
        }

        // ---------- Continuar assistindo ----------
        val rest = continuing.drop(1)
        if (rest.isNotEmpty()) {
            V5Row(stringResource(R.string.v5_continue_watching), horizontalPadding = pad) {
                items(rest, key = { (if (it is V5Continue.Series) "s" else "m") + it.hashCode() }) { item ->
                    when (item) {
                        is V5Continue.Series -> {
                            val e = item.e
                            val prog by produceState<Pair<Int, Long>?>(null, e.lastEpisodeId) { value = vm.episodeProgress(e.lastEpisodeId) }
                            val left = prog?.second?.takeIf { it > 0 }?.let { v5Duration(it) }
                            V5ProgressCard(
                                title = e.title,
                                meta = stringResource(R.string.v5_ep_short, e.lastSeasonNumber, e.lastEpisodeNum) +
                                    (left?.let { " · " + stringResource(R.string.v5_left, it) } ?: ""),
                                imageUrl = rememberArtwork(e.coverUrl, "s" + e.seriesId) { series(e.title, null) },
                                percent = prog?.first ?: 0,
                                width = cardW,
                                onClick = { onOpenSeries(SeriesOpenArgs(e.seriesId, e.title, e.coverUrl, e.lastSeasonNumber, e.lastEpisodeId)) }
                            )
                        }
                        is V5Continue.Movie -> {
                            val e = item.e
                            val pct = if (e.durationMs > 0) ((e.positionMs * 100) / e.durationMs).toInt() else 0
                            V5ProgressCard(
                                title = e.title,
                                meta = stringResource(R.string.v5_movie) +
                                    (v5Remaining(e.positionMs, e.durationMs)?.let { " · " + stringResource(R.string.v5_left, it) } ?: ""),
                                imageUrl = rememberArtwork(e.posterUrl, "m" + e.movieId) { movie(e.title, null, e.movieId, e.containerExtension) },
                                percent = pct,
                                width = cardW,
                                onClick = {
                                    onPlay(
                                        PlayerArgs(
                                            kind = PlayerKind.MOVIE, streamId = e.movieId, title = e.title,
                                            containerExtension = e.containerExtension, posterUrl = e.posterUrl,
                                            categoryId = e.categoryId, startPositionMs = e.positionMs
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // ---------- Ao vivo agora ----------
        if (liveNow.isNotEmpty()) {
            val ctx = LocalContext.current
            val fmt = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
            V5Row(stringResource(R.string.v5_live_now), horizontalPadding = pad) {
                items(liveNow, key = { it.channelId }) { ch ->
                    V5LiveCard(
                        channel = ch.name,
                        logoUrl = ch.logoUrl,
                        show = ch.show,
                        endsAt = ch.stopMs.takeIf { it > 0 }?.let { stringResource(R.string.v5_until, fmt.format(java.util.Date(it))) },
                        percent = ch.percent(now),
                        width = if (phone) 230.dp else 260.dp,
                        onClick = {
                            onPlay(
                                PlayerArgs(
                                    kind = PlayerKind.LIVE, streamId = ch.channelId, title = ch.name,
                                    containerExtension = null, posterUrl = ch.logoUrl, categoryId = ch.categoryId
                                )
                            )
                        }
                    )
                }
            }
        }

        // ---------- Minha lista ----------
        if (myList.isNotEmpty()) {
            V5Row(stringResource(R.string.v5_my_list), horizontalPadding = pad) {
                items(myList, key = { it.type.name + it.id }) { item ->
                    val w = if (phone) 104.dp else 120.dp
                    Column(Modifier.width(w), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        V5Card(
                            onClick = {
                                if (item.type == ContentType.SERIES) onOpenSeries(SeriesOpenArgs(item.id, item.name, item.imageUrl))
                                else onOpenMovie(
                                    PlayerArgs(
                                        kind = PlayerKind.MOVIE, streamId = item.id, title = item.name,
                                        containerExtension = item.ext, posterUrl = item.imageUrl, categoryId = item.categoryId
                                    )
                                )
                            },
                            modifier = Modifier.width(w).height(w * 3 / 2)
                        ) {
                            val img = rememberArtwork(item.imageUrl, item.type.name + item.id) {
                                if (item.type == ContentType.SERIES) series(item.name, null) else movie(item.name, null, item.id, item.ext)
                            }
                            V5Image(img, Modifier.fillMaxSize(), fallback = item.name)
                        }
                        Text(item.name, color = p.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Banner da versão gratuita (#29) — some no Premium.
        com.iptv.app.ads.AdBanner(
            placement = com.iptv.app.ads.AdPlacement.HOME,
            modifier = Modifier.padding(horizontal = pad)
        )
    }
    }
}

@Composable
private fun V5Hero(
    title: String,
    kicker: String,
    meta: List<String>,
    synopsis: String?,
    image: String?,
    imageIsBackdrop: Boolean,
    percent: Int?,
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String,
    secondaryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onSecondary: () -> Unit,
    focus: FocusRequester,
    phone: Boolean,
    height: Dp,
    pad: Dp
) {
    val p = LocalAppPalette.current
    val short = height < 240.dp
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        // Imagem à direita (pôster) ou de fundo (imagem larga), sumindo no fundo da tela.
        if (imageIsBackdrop || phone) {
            V5Image(image, Modifier.fillMaxSize())
        } else {
            Row(Modifier.fillMaxSize()) {
                Spacer(Modifier.weight(0.45f))
                V5Image(image, Modifier.weight(0.55f).fillMaxHeight(), contentScale = ContentScale.Crop)
            }
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(
                    0f to p.background, (if (phone) 0.6f else 0.42f) to p.background.copy(alpha = 0.85f), 1f to Color.Transparent
                )
            )
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to p.background)))
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = pad, end = pad, bottom = if (phone) 8.dp else 16.dp)
                .fillMaxWidth(if (phone) 0.92f else 0.5f),
            verticalArrangement = Arrangement.spacedBy(if (phone) 6.dp else 8.dp)
        ) {
            V5Badge(kicker)
            Text(
                title, color = p.text,
                style = (if (phone) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineMedium).copy(fontWeight = FontWeight.Bold),
                maxLines = if (phone) 2 else 1, overflow = TextOverflow.Ellipsis
            )
            if (meta.isNotEmpty() && !short) {
                Text(meta.joinToString("  ·  "), color = p.textSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
            if (!synopsis.isNullOrBlank() && !phone && !short) {
                Text(synopsis, color = p.text.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (percent != null && percent in 1..99) V5Progress(percent, Modifier.width(220.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                V5Button(primaryText, onPrimary, Modifier.focusRequester(focus), icon = Icons.Filled.PlayArrow)
                V5Button(secondaryText, onSecondary, icon = secondaryIcon, primary = false)
            }
        }
    }
}

@Composable
private fun V5Welcome(onNavigate: (String) -> Unit, focus: FocusRequester, phone: Boolean, height: Dp, pad: Dp) {
    val p = LocalAppPalette.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.horizontalGradient(listOf(p.background, p.primaryContainer.copy(alpha = 0.6f))))
    ) {
        Column(
            Modifier.align(Alignment.CenterStart).padding(horizontal = pad).fillMaxWidth(if (phone) 0.95f else 0.55f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.v5_welcome_title), color = p.text,
                style = (if (phone) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge).copy(fontWeight = FontWeight.Bold)
            )
            Text(stringResource(R.string.v5_welcome_body), color = p.textSecondary, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                V5Button(stringResource(R.string.tab_live), { onNavigate("live") }, Modifier.focusRequester(focus), icon = Icons.Filled.LiveTv)
                V5Button(stringResource(R.string.tab_movies), { onNavigate("movies") }, icon = Icons.Filled.Movie, primary = false)
                V5Button(stringResource(R.string.tab_series), { onNavigate("series") }, icon = Icons.Filled.Tv, primary = false)
            }
        }
    }
}
