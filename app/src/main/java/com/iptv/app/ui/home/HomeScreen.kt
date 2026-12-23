package com.iptv.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.activity.compose.BackHandler
import com.iptv.app.ui.common.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import com.iptv.app.ui.common.CatalogLoadingScreen
import com.iptv.app.ui.common.FormFactor
import com.iptv.app.ui.common.rememberTvDim
import com.iptv.app.ui.continueWatching.ContinueWatchingScreen
import com.iptv.app.ui.favorites.FavoritesScreen
import com.iptv.app.ui.live.ChannelDetailScreen
import com.iptv.app.ui.live.LiveSection
import com.iptv.app.ui.movies.MovieDetailScreen
import com.iptv.app.ui.movies.MoviesSection
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.ui.graphics.vector.ImageVector
import com.iptv.app.ui.parental.ParentalSession
import com.iptv.app.ui.player.LocalPlaybackHolder
import com.iptv.app.ui.player.MiniPlayer
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.search.SearchScreen
import com.iptv.app.ui.series.SeriesDetailScreen
import com.iptv.app.ui.series.SeriesSection
import com.iptv.app.ui.settings.SettingsScreen
import com.iptv.app.ui.update.UpdatePromptHost
import com.iptv.app.ui.watchlist.WatchlistScreen
import kotlinx.coroutines.launch

private data class TabSpec(val label: Int, val key: String, val icon: ImageVector)

/**
 * Args para abrir a tela de detalhe de uma série. Quando vem do "Continuar
 * Assistindo" carregamos também o último episódio para que o detalhe já abra
 * com a temporada selecionada e a lista de episódios visível, em vez de
 * tocar direto (o usuário pediu o detalhe pra escolher por onde continuar).
 */
data class SeriesOpenArgs(
    val id: Int,
    val title: String,
    val cover: String?,
    val initialSeasonNumber: Int? = null,
    val initialEpisodeId: String? = null
)

private val ALL_TABS = listOf(
    TabSpec(com.iptv.app.R.string.tab_home, "home", Icons.Filled.Home),
    TabSpec(com.iptv.app.R.string.tab_search, "search", Icons.Filled.Search),
    TabSpec(com.iptv.app.R.string.tab_live, "live", Icons.Filled.LiveTv),
    TabSpec(com.iptv.app.R.string.tab_movies, "movies", Icons.Filled.Movie),
    TabSpec(com.iptv.app.R.string.tab_series, "series", Icons.Filled.Tv),
    TabSpec(com.iptv.app.R.string.tab_favorites, "favorites", Icons.Filled.Favorite),
    TabSpec(com.iptv.app.R.string.tab_watchlist, "watchlist", Icons.Filled.Bookmark),
    TabSpec(com.iptv.app.R.string.tab_settings, "settings", Icons.Filled.Settings)
)

/** Search and Settings are hidden in Kids mode — children shouldn't be able to
 *  edit credentials or jump to arbitrary content via free-text search. */
private val KIDS_HIDDEN = setOf("search", "settings", "watchlist")

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    onPlay: (PlayerArgs) -> Unit,
    onLogout: () -> Unit,
    /** Aba, categoria ou busca pedida por voz ou deep link (#52). */
    request: com.iptv.app.voice.HomeRequest? = null,
    onRequestConsumed: () -> Unit = {},
    /** Abre "Quem está assistindo?" (avatar do topo no modelo Novo). */
    onSwitchProfile: (() -> Unit)? = null,
    vm: HomeViewModel = hiltViewModel()
) {
    // Modelo de telas (5.0): Novo ou Legado. O Legado segue exatamente igual.
    val v5 = com.iptv.app.ui.v5.LocalAppLayout.current == com.iptv.app.ui.v5.AppLayout.NEW
    val v5Touch = com.iptv.app.ui.common.rememberTvDim().useTouchUi
    // Central multimídia no modelo Novo: o Início vira o modo carro.
    val v5Car = com.iptv.app.ui.common.rememberTvDim().deviceClass == com.iptv.app.ui.common.DeviceClass.AUTOMOTIVE
    val kidsMode by vm.kidsMode.collectAsState()
    val headerBackController = remember { com.iptv.app.ui.common.HeaderBackController() }
    val visibleTabs = remember(kidsMode) {
        if (kidsMode) ALL_TABS.filter { it.key !in KIDS_HIDDEN } else ALL_TABS
    }
    var selectedKey by rememberSaveable { mutableStateOf(visibleTabs.first().key) }
    // If the user just entered Kids mode and was on a hidden tab, snap back to home.
    androidx.compose.runtime.LaunchedEffect(kidsMode) {
        if (visibleTabs.none { it.key == selectedKey }) {
            selectedKey = visibleTabs.first().key
        }
    }
    val parental = remember { ParentalSession() }
    var openSeries by remember { mutableStateOf<SeriesOpenArgs?>(null) }
    var openMovie by remember { mutableStateOf<PlayerArgs?>(null) }
    var openChannel by remember { mutableStateOf<com.iptv.app.domain.model.LiveChannel?>(null) }
    // Estado da Busca elevado pra cá: rememberSaveable dentro de um `when`
    // não restaurava ao voltar para a aba — o slot é destruído quando outro
    // ramo do `when` ganha (ex.: openSeries != null). Mantendo aqui o
    // termo/filtro sobrevivem à ida ao player e à entrada em séries.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchFilter by rememberSaveable {
        mutableStateOf(com.iptv.app.ui.search.SearchFilter.ALL)
    }
    // Elevado para sobreviver à entrada/saída do MovieDetailScreen e do player.
    // Antes ficava dentro de MoviesSection com rememberSaveable, mas o `when` de
    // detail/aba desmontava o composable e o estado se perdia ao voltar do
    // player — o usuário caía no grid de categorias.
    var moviesSelectedCat by rememberSaveable { mutableStateOf<String?>(null) }
    var seriesSelectedCat by rememberSaveable { mutableStateOf<String?>(null) }
    // Busca local de Filmes elevada para cá pelo mesmo motivo de moviesSelectedCat:
    // o `when` desmonta a seção ao abrir o detalhe do filme e o rememberSaveable
    // interno se perdia. Mantida até o usuário trocar de categoria ou sair do menu.
    var moviesLocalFilter by rememberSaveable { mutableStateOf("") }
    val initialLoading by vm.initialLoading.collectAsState()
    val bootstrapProgress by vm.bootstrapProgress.collectAsState()
    val backgroundProgress by vm.backgroundProgress.collectAsState()
    val playbackHolder = LocalPlaybackHolder.current
    val miniPlayerFormFactor = com.iptv.app.ui.common.rememberTvDim().formFactor
    // TV/Tablet have no D-pad-reachable dock for the mini-player, and audio
    // bleeding into the menus is more annoying than convenient — only phones
    // get the strip.
    val showMiniPlayer = playbackHolder?.minimized?.value == true &&
        playbackHolder.player != null &&
        miniPlayerFormFactor == com.iptv.app.ui.common.FormFactor.Phone

    // Exit confirmation: o back na raiz da Home (sem detalhe aberto e sem
    // back-stack interno de seção) pede confirmação antes de fechar o app.
    // Confirmando, libera o player — sem isso o áudio às vezes continua
    // tocando porque o onDestroy do MainActivity nem sempre é disparado
    // (Android pode segurar o processo ao recolher para o launcher).
    val context = LocalContext.current
    var showExitDialog by remember { mutableStateOf(false) }
    val canHandleBack = openMovie == null &&
        openChannel == null &&
        openSeries == null &&
        headerBackController.sectionBack.value == null
    BackHandler(enabled = canHandleBack) { showExitDialog = true }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(com.iptv.app.R.string.exit_title)) },
            text = { Text(stringResource(com.iptv.app.R.string.exit_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showExitDialog = false
                    playbackHolder?.release()
                    (context as? Activity)?.finish()
                }) { Text(stringResource(com.iptv.app.R.string.exit_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(stringResource(com.iptv.app.R.string.exit_no))
                }
            }
        )
    }

    LaunchedEffect(Unit) { vm.bootstrapCatalog() }
    // Novo: trocou de perfil pelo avatar do topo → recarrega como o Legado faz.
    LaunchedEffect(Unit) {
        if (com.iptv.app.ui.v5.V5ProfilesViewModel.pendingRefresh) {
            com.iptv.app.ui.v5.V5ProfilesViewModel.pendingRefresh = false
            vm.refreshAll()
        }
    }

    if (initialLoading) {
        CatalogLoadingScreen(bootstrapProgress)
        return
    }

    var liveRequestedCat by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(request) {
        val r = request ?: return@LaunchedEffect
        if (visibleTabs.any { it.key == r.tab }) {
            openMovie = null
            openChannel = null
            openSeries = null
            moviesLocalFilter = ""
            r.query?.let {
                searchQuery = it
                searchFilter = com.iptv.app.ui.search.SearchFilter.ALL
            }
            r.categoryId?.let { id ->
                when (r.tab) {
                    "live" -> liveRequestedCat = id
                    "movies" -> { moviesSelectedCat = id; vm.loadMovies(id) }
                    "series" -> { seriesSelectedCat = id; vm.loadSeries(id) }
                }
            }
            selectedKey = r.tab
        }
        onRequestConsumed()
    }

    // Mini-player: ⏭/⏮ do fone, do carro e da voz trocam de canal sem reabrir
    // a tela cheia.
    val skipScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.DisposableEffect(showMiniPlayer, playbackHolder) {
        if (!showMiniPlayer || playbackHolder == null) return@DisposableEffect onDispose { }
        val controls = object : com.iptv.app.ui.player.PlayerControls {
            override fun skip(delta: Int): Boolean {
                val list = playbackHolder.liveSiblings
                val current = playbackHolder.args.value ?: return false
                val index = list.indexOfFirst { it.streamId == current.streamId }
                if (current.kind != com.iptv.app.ui.player.PlayerKind.LIVE || list.size < 2 || index < 0) return false
                val next = list[(index + delta).mod(list.size)]
                skipScope.launch {
                    val url = vm.previewUrl(next.streamId) ?: return@launch
                    val player = playbackHolder.player ?: return@launch
                    playbackHolder.args.value = PlayerArgs(
                        kind = com.iptv.app.ui.player.PlayerKind.LIVE,
                        streamId = next.streamId,
                        title = next.name,
                        containerExtension = null
                    )
                    player.setMediaItem(
                        androidx.media3.common.MediaItem.Builder()
                            .setUri(url)
                            .setMediaMetadata(
                                androidx.media3.common.MediaMetadata.Builder().setTitle(next.name).build()
                            )
                            .build()
                    )
                    player.prepare()
                    player.play()
                }
                return true
            }
        }
        playbackHolder.controls = controls
        onDispose { if (playbackHolder.controls === controls) playbackHolder.controls = null }
    }

    // Movies open the detail screen first; other kinds (live, episode) play immediately.
    val handlePlay: (PlayerArgs) -> Unit = { args ->
        if (args.kind == com.iptv.app.ui.player.PlayerKind.MOVIE && args.startPositionMs == 0L) {
            openMovie = args
        } else {
            onPlay(args)
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(
        com.iptv.app.ui.common.LocalHeaderBack provides headerBackController
    ) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        UpdatePromptHost()
        if (v5) com.iptv.app.ui.v5.LayoutNoticeHost()
        // Filmes e séries chegando em segundo plano (#32): por cima do
        // conteúdo, no canto, sem ocupar espaço do menu.
        BackgroundCatalogChip(
            backgroundProgress,
            Modifier
                .align(Alignment.BottomEnd)
                .zIndex(1f)
                .padding(16.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    // Modelo Novo no toque: a barra inferior pinta até a borda e cuida do
                    // espaço da barra de gestos; o resto da tela ganha a margem aqui.
                    if (v5 && v5Touch) WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    else WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                    )
                )
        ) {
            // When a detail screen is open, surface its Back action up here in
            // the top bar (next to the logo) so the action lives in a stable
            // place instead of floating loose inside each detail.
            // SeriesDetail has its own nested back (season -> series root), so
            // it keeps its in-screen back button; we only hoist Back to the
            // header for the flat detail screens.
            // Detail screens take precedence over section-internal back state
            // — closing the detail must always pop the detail first.
            val sectionBack = headerBackController.sectionBack.value
            val headerBack: (() -> Unit)? = when {
                openMovie != null -> ({ openMovie = null })
                openChannel != null -> ({ openChannel = null })
                sectionBack != null -> sectionBack
                else -> null
            }
            val selectTab: (String) -> Unit = {
                openMovie = null
                openChannel = null
                openSeries = null
                if (it != "movies") moviesLocalFilter = ""
                selectedKey = it
            }
            // Novo: detalhe de filme/série em tela cheia, sem o topo.
            val v5FullDetail = v5 && (openMovie != null || openSeries != null)
            if (v5 && !v5FullDetail) {
                V5Header(
                    touch = v5Touch,
                    visibleTabs = visibleTabs,
                    selectedKey = selectedKey,
                    onSelected = selectTab,
                    onBack = headerBack,
                    onSwitchProfile = onSwitchProfile
                )
            }
            if (!v5) TopBar(
                tabs = visibleTabs,
                selectedKey = selectedKey,
                onSelected = {
                    // Tapping a tab must take the user out of any open detail
                    // — otherwise switching from "Movies → ${movie}" to Series
                    // keeps the movie detail visible because the detail layer
                    // wins over the tab-content layer in the `when` below.
                    openMovie = null
                    openChannel = null
                    openSeries = null
                    // Sair do menu Filmes limpa a busca local (requisito: manter
                    // só enquanto o usuário fica no menu/categoria).
                    if (it != "movies") moviesLocalFilter = ""
                    selectedKey = it
                },
                onBack = headerBack
            )
            Box(Modifier.weight(1f)) {
            when {
                v5 && openMovie != null -> com.iptv.app.ui.v5.V5MovieDetail(
                    args = openMovie!!,
                    onPlay = onPlay,
                    onBack = { openMovie = null }
                )
                v5 && openSeries != null -> {
                    val args = openSeries!!
                    androidx.compose.runtime.key(args.id) {
                        com.iptv.app.ui.v5.V5SeriesDetail(
                            seriesId = args.id,
                            title = args.title,
                            coverUrl = args.cover,
                            initialSeasonNumber = args.initialSeasonNumber,
                            initialEpisodeId = args.initialEpisodeId,
                            onBack = { openSeries = null },
                            onPlay = onPlay
                        )
                    }
                }
                openMovie != null -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        MovieDetailScreen(
                            args = openMovie!!,
                            // Não limpa o detalhe ao mandar pro player: assim, voltar
                            // do player retorna pro detalhe (mesmo onde o usuário
                            // clicou Assistir). Segundo Voltar fecha o detalhe e cai
                            // na lista/origem. Antes limpávamos, e ao voltar caía
                            // direto na origem — inconsistente com a UX de TV.
                            onPlay = onPlay,
                            onBack = { openMovie = null }
                        )
                    }
                    // Banner da versão gratuita (#29) — some no Premium.
                    com.iptv.app.ads.AdBanner(
                        placement = com.iptv.app.ads.AdPlacement.DETAIL,
                        modifier = Modifier.padding(
                            horizontal = com.iptv.app.ui.common.rememberTvDim().ScreenPadding,
                            vertical = 6.dp
                        )
                    )
                }
                openChannel != null -> ChannelDetailScreen(
                    channel = openChannel!!,
                    onBack = { openChannel = null },
                    onPlay = onPlay
                )
                openSeries != null -> {
                    val args = openSeries!!
                    SeriesDetailScreen(
                        seriesId = args.id,
                        title = args.title,
                        coverUrl = args.cover,
                        initialSeasonNumber = args.initialSeasonNumber,
                        initialEpisodeId = args.initialEpisodeId,
                        onBack = { openSeries = null },
                        // Mesmo padrão do filme: ao voltar do player o usuário
                        // cai no detalhe da série; segundo Voltar fecha o
                        // detalhe e vai pra lista/origem.
                        onPlay = onPlay
                    )
                }
                else -> when (selectedKey) {
                    "home" -> if (v5 && v5Car) com.iptv.app.ui.v5.V5CarHome(onPlay = onPlay)
                    else if (v5) com.iptv.app.ui.v5.V5HomeScreen(
                        onPlay = onPlay,
                        onOpenMovie = handlePlay,
                        onOpenSeries = { args -> openSeries = args },
                        onNavigate = { key -> selectTab(key) }
                    ) else Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) {
                            ContinueWatchingScreen(
                                onPlay = onPlay,
                                // Cards recomendados de filmes abrem a tela de
                                // detalhe (sinopse + botão Assistir). Continue
                                // Watching de série abre o detalhe com a temporada
                                // do último episódio aberta — em vez de tocar direto
                                // o usuário escolhe por onde continuar.
                                onOpenMovie = handlePlay,
                                onOpenSeries = { args -> openSeries = args },
                                onNavigate = { key -> selectedKey = key }
                            )
                        }
                        // Banner da versão gratuita (#29) — some no Premium.
                        com.iptv.app.ads.AdBanner(
                            placement = com.iptv.app.ads.AdPlacement.HOME,
                            modifier = Modifier.padding(
                                horizontal = com.iptv.app.ui.common.rememberTvDim().ScreenPadding,
                                vertical = 6.dp
                            )
                        )
                    }
                    "search" -> if (v5) com.iptv.app.ui.v5.V5SearchScreen(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        filter = searchFilter,
                        onFilterChange = { searchFilter = it },
                        onPlay = onPlay,
                        onOpenMovie = handlePlay,
                        onOpenSeries = { id, title, cover -> openSeries = SeriesOpenArgs(id, title, cover) }
                    ) else SearchScreen(
                        onPlay = handlePlay,
                        onOpenSeries = { id, title, cover ->
                            openSeries = SeriesOpenArgs(id, title, cover)
                        },
                        onOpenChannel = { ch -> openChannel = ch },
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        filter = searchFilter,
                        onFilterChange = { searchFilter = it }
                    )
                    "live" -> LiveSection(
                        vm = vm,
                        parental = parental,
                        onPlay = onPlay,
                        requestedCat = liveRequestedCat,
                        onRequestedCatConsumed = { liveRequestedCat = null }
                    )
                    "movies" -> MoviesSection(
                        vm = vm,
                        parental = parental,
                        onPlay = handlePlay,
                        onPlayDirect = onPlay,
                        selectedCat = moviesSelectedCat,
                        onSelectedCatChange = {
                            // Trocar de categoria zera a busca local.
                            if (it != moviesSelectedCat) moviesLocalFilter = ""
                            moviesSelectedCat = it
                        },
                        localFilter = moviesLocalFilter,
                        onLocalFilterChange = { moviesLocalFilter = it }
                    )
                    "series" -> SeriesSection(
                        vm = vm,
                        onPlay = onPlay,
                        selectedCat = seriesSelectedCat,
                        onSelectedCatChange = { seriesSelectedCat = it }
                    )
                    "favorites" -> FavoritesScreen(
                        vm = vm,
                        onPlay = handlePlay,
                        onOpenSeries = { id, title, cover ->
                            openSeries = SeriesOpenArgs(id, title, cover)
                        }
                    )
                    "watchlist" -> WatchlistScreen(
                        vm = vm,
                        onPlay = handlePlay,
                        onOpenSeries = { id, title, cover ->
                            openSeries = SeriesOpenArgs(id, title, cover)
                        }
                    )
                    "settings" -> SettingsScreen(vm = vm, onLogout = onLogout)
                }
            }
            }
            // Com o teclado aberto a barra some: não rouba espaço do campo sendo digitado.
            val imeOpen = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
            if (v5 && v5Touch && !v5FullDetail && !imeOpen) {
                com.iptv.app.ui.v5.V5BottomBar(
                    items = v5PhoneItems(visibleTabs),
                    selectedKey = selectedKey,
                    onSelected = selectTab
                )
            } else if (v5 && v5Touch) {
                // Sem a barra (detalhe aberto ou teclado): reserva o espaço do teclado/gestos.
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
            }
        }
        // O chip de horário de hora em hora fica na raiz do app (AppNav), para
        // aparecer também no player.
        if (showMiniPlayer && playbackHolder != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    // MiniPlayer lives outside the Column that owns the
                    // safeDrawing insets, so it must claim them itself —
                    // otherwise it slides under the gesture bar / notch.
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                        )
                    )
            ) {
                MiniPlayer(
                    holder = playbackHolder,
                    onExpand = {
                        playbackHolder.args.value?.let { onPlay(it) }
                    }
                )
            }
        }
    }
    } // CompositionLocalProvider(LocalHeaderBack)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TopBar(
    tabs: List<TabSpec>,
    selectedKey: String,
    onSelected: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val dim = rememberTvDim()
    val selectedIndex = tabs.indexOfFirst { it.key == selectedKey }.coerceAtLeast(0)
    if (dim.useTouchUi) {
        // Dispositivos touch (celular, tablet, multimídia de carro): o TabRow
        // do tv.material3 só dispara `onClick` após o D-pad focar, então o
        // toque ficava sem efeito e o usuário travava no menu. Usamos o
        // layout Phone (banner + LazyRow de PhoneTab clicáveis) — em Tablet o
        // banner fica um pouco maior para não parecer subdimensionado.
        val bannerHeight = if (dim.formFactor == FormFactor.Phone) 28.dp else 36.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                // `safeDrawing.only(Top)` covers the camera cutout / Dynamic Island,
                // not just the basic status bar (`WindowInsets.statusBars` leaves
                // notches uncovered on some manufacturers' edge-to-edge layouts).
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dim.ScreenPadding, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    // Centralised back button: the detail screens hide their
                    // own button and surface it here so the user always finds
                    // the action in the same spot.
                    com.iptv.app.ui.common.TouchableButton(onClick = onBack) {
                        androidx.compose.material3.Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(com.iptv.app.R.string.back)
                        )
                    }
                }
                com.iptv.app.ui.common.AnimatedTartaLogo(size = bannerHeight + 8.dp)
            }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = dim.ScreenPadding, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(tabs) { _, spec ->
                    PhoneTab(
                        label = stringResource(spec.label),
                        icon = spec.icon,
                        selected = spec.key == selectedKey,
                        onClick = { onSelected(spec.key) }
                    )
                }
            }
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dim.ScreenPadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onBack != null) {
            com.iptv.app.ui.common.TouchableButton(onClick = onBack) {
                androidx.compose.material3.Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(com.iptv.app.R.string.back)
                )
            }
        }
        // Logo animado no lugar do nome por extenso (#37).
        com.iptv.app.ui.common.AnimatedTartaLogo(size = 40.dp)
        // Dois indicadores distintos:
        //  - Selecionado (após OK): pílula preenchida (mostra qual menu
        //    está realmente ativo, mesmo quando o foco está em outro lugar).
        //  - Focado (navegando com D-pad, ainda não confirmou): contorno
        //    vazado, fundo transparente.
        // Antes só o foco era destacado e a seleção real ficava invisível.
        var focusedIndex by remember(selectedIndex) { mutableStateOf(selectedIndex) }
        // Quando o TabRow recebe foco vindo do conteúdo abaixo (D-pad pra
        // cima), o sistema cai no último Tab focado anteriormente — não no
        // selecionado. Forçamos o foco a voltar para o Tab ativo via
        // FocusRequester, reentrando no menu correto.
        val tabRequesters = remember(tabs.size) {
            List(tabs.size) { androidx.compose.ui.focus.FocusRequester() }
        }
        var tabRowHadFocus by remember { mutableStateOf(false) }
        val primary = androidx.tv.material3.MaterialTheme.colorScheme.primary
        TabRow(
            selectedTabIndex = selectedIndex,
            modifier = Modifier
                .padding(start = 4.dp)
                .onFocusChanged { state ->
                    if (state.hasFocus && !tabRowHadFocus) {
                        // Reentrando: alinha o foco visual no selecionado.
                        focusedIndex = selectedIndex
                        runCatching { tabRequesters[selectedIndex].requestFocus() }
                    }
                    tabRowHadFocus = state.hasFocus
                },
            indicator = { tabPositions, doesTabRowHaveFocus ->
                // Camada 1: pílula preenchida no item REALMENTE selecionado.
                tabPositions.getOrNull(selectedIndex)?.let { pos ->
                    androidx.tv.material3.TabRowDefaults.PillIndicator(
                        currentTabPosition = pos,
                        activeColor = primary,
                        inactiveColor = primary.copy(alpha = 0.6f),
                        doesTabRowHaveFocus = doesTabRowHaveFocus
                    )
                }
                // Camada 2: contorno no item em FOCO quando difere do
                // selecionado. Quando coincidem a pílula já dá o feedback.
                if (doesTabRowHaveFocus && focusedIndex != selectedIndex) {
                    tabPositions.getOrNull(focusedIndex)?.let { pos ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentSize(Alignment.BottomStart)
                                .offset(x = pos.left, y = pos.top)
                                .width(pos.width)
                                .height(pos.height)
                                .border(
                                    width = 2.dp,
                                    color = primary,
                                    shape = RoundedCornerShape(50)
                                )
                        )
                    }
                }
            }
        ) {
            tabs.forEachIndexed { index, spec ->
                val isSelected = spec.key == selectedKey
                val isFocusedOnly = focusedIndex == index && !isSelected
                Tab(
                    selected = isSelected,
                    onFocus = { focusedIndex = index },
                    onClick = { onSelected(spec.key) },
                    modifier = Modifier.focusRequester(tabRequesters[index]),
                    // Contraste de texto por estado:
                    //  - selecionado (pílula preenchida) → cor sobre o destaque;
                    //  - apenas focado (contorno) → cor de destaque;
                    //  - inativo → cinza.
                    colors = androidx.tv.material3.TabDefaults.pillIndicatorTabColors(
                        contentColor = if (isFocusedOnly) primary
                            else androidx.tv.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        inactiveContentColor = androidx.tv.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContentColor = androidx.tv.material3.MaterialTheme.colorScheme.onPrimary,
                        focusedContentColor = if (isSelected)
                            androidx.tv.material3.MaterialTheme.colorScheme.onPrimary
                            else primary,
                        focusedSelectedContentColor = androidx.tv.material3.MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.material3.LocalContentColor provides
                                androidx.tv.material3.LocalContentColor.current
                        ) {
                            androidx.compose.material3.Icon(
                                spec.icon,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(stringResource(spec.label), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Aviso flutuante no canto inferior direito enquanto filmes e séries carregam
 * em segundo plano depois do primeiro acesso (#32) — o app já está liberado,
 * mas o usuário sabe que o catálogo ainda está chegando. Não focável e fora
 * do menu superior (ao lado das abas ele empurrava "Config" para fora).
 */
@Composable
private fun BackgroundCatalogChip(
    progress: com.iptv.app.data.cache.CatalogCacheRepository.BootstrapProgress?,
    modifier: Modifier = Modifier
) {
    if (progress == null || progress.total <= 0) return
    val pct = (progress.current * 100 / progress.total).coerceIn(0, 99)
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        androidx.compose.material3.CircularProgressIndicator(
            progress = { pct / 100f },
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp
        )
        Text(
            stringResource(com.iptv.app.R.string.catalog_background_progress, pct),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun PhoneTab(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        androidx.compose.material3.Icon(
            icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(16.dp)
        )
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

// ---------------------------------------------------------------------------
// Modelo de telas Novo (5.0): topo e barra de baixo. O Legado usa TopBar acima.
// ---------------------------------------------------------------------------

/** Itens da barra de baixo do celular/central no Novo, respeitando o modo Kids. */
private fun v5PhoneItems(visibleTabs: List<TabSpec>): List<com.iptv.app.ui.v5.V5PhoneItem> {
    val keys = visibleTabs.map { it.key }.toSet()
    return listOf(
        com.iptv.app.ui.v5.V5PhoneItem(listOf("home"), com.iptv.app.R.string.tab_home, Icons.Filled.Home),
        com.iptv.app.ui.v5.V5PhoneItem(listOf("live"), com.iptv.app.R.string.tab_live, Icons.Filled.LiveTv),
        com.iptv.app.ui.v5.V5PhoneItem(listOf("movies", "series"), com.iptv.app.R.string.v5_movies_series, Icons.Filled.Movie),
        com.iptv.app.ui.v5.V5PhoneItem(listOf("search"), com.iptv.app.R.string.tab_search, Icons.Filled.Search),
        com.iptv.app.ui.v5.V5PhoneItem(listOf("favorites", "watchlist"), com.iptv.app.R.string.v5_my_list, Icons.Filled.Bookmark)
    ).mapNotNull { item ->
        val allowed = item.keys.filter { it in keys }
        if (allowed.isEmpty()) null else item.copy(keys = allowed)
    }
}

@Composable
private fun V5Header(
    touch: Boolean,
    visibleTabs: List<TabSpec>,
    selectedKey: String,
    onSelected: (String) -> Unit,
    onBack: (() -> Unit)?,
    onSwitchProfile: (() -> Unit)?
) {
    val profilesVm: com.iptv.app.ui.v5.V5ProfilesViewModel = hiltViewModel()
    val settings by profilesVm.state.collectAsState()
    val profileName = profilesVm.active(settings)?.name
    val hasSettings = visibleTabs.any { it.key == "settings" }
    if (touch) {
        com.iptv.app.ui.v5.V5PhoneTopBar(
            onBack = onBack,
            profileName = profileName,
            onProfile = onSwitchProfile,
            onSettings = if (hasSettings) ({ onSelected("settings") }) else null,
            settingsSelected = selectedKey == "settings"
        )
        val keys = visibleTabs.map { it.key }.toSet()
        val segments = when (selectedKey) {
            "movies", "series" -> listOf("movies" to com.iptv.app.R.string.tab_movies, "series" to com.iptv.app.R.string.tab_series)
            "favorites", "watchlist" -> listOf("favorites" to com.iptv.app.R.string.tab_favorites, "watchlist" to com.iptv.app.R.string.tab_watchlist)
            else -> emptyList()
        }.filter { it.first in keys }
        com.iptv.app.ui.v5.V5Segments(segments, selectedKey, onSelected)
    } else {
        com.iptv.app.ui.v5.V5TopBar(
            tabs = visibleTabs.map { com.iptv.app.ui.v5.V5Tab(it.key, it.label, it.icon) },
            selectedKey = selectedKey,
            onSelected = onSelected,
            onBack = onBack,
            profileName = profileName,
            onProfile = onSwitchProfile,
            showSettings = hasSettings
        )
    }
}
