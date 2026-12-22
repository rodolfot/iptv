package com.iptv.app.ui.movies

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items as lazyListItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iptv.app.R
import com.iptv.app.ui.common.focusMemoryItem
import com.iptv.app.ui.common.restoreFocusFrom
import com.iptv.app.domain.model.Category
import com.iptv.app.domain.model.Movie
import com.iptv.app.domain.sort.SortOption
import com.iptv.app.ui.common.AdvancedFilters
import com.iptv.app.ui.common.ErrorState
import com.iptv.app.ui.common.LocalFilterField
import com.iptv.app.ui.common.PosterCard
import com.iptv.app.ui.common.SortMenuButton
import com.iptv.app.ui.common.TouchableButton
import com.iptv.app.ui.common.parseYear

/**
 * Layout TV/Tablet do menu Filmes — inspirado em LiveChannelsScreen.
 * Coluna esquerda: lista permanente de categorias.
 * Painel direito: barra com busca + filtros + sort, e grid de pôsteres.
 */
@Composable
fun MoviesCategoriesScreen(
    categories: List<Category>,
    selectedCategoryId: String,
    movies: List<Movie>,
    isCategoryAdult: Boolean,
    isParentalUnlocked: Boolean,
    loading: Boolean,
    error: String?,
    advancedFilters: AdvancedFilters,
    onAdvancedFiltersClick: () -> Unit,
    localFilter: String,
    onLocalFilterChange: (String) -> Unit,
    /** Publica a lista ordenada/filtrada visível como fila do player (botão Próximo). */
    onSetMovieQueue: (List<Movie>) -> Unit,
    sort: SortOption,
    onSortChange: (SortOption) -> Unit,
    onCategorySelected: (String) -> Unit,
    onMovieClick: (Movie) -> Unit,
    onMovieDirectPlay: (Movie) -> Unit,
    onRetry: () -> Unit,
    countByCategory: Map<String, Int> = emptyMap(),
    /** Mapa movieId → (watched, percent) usado pelos badges nos cards. */
    movieProgress: Map<Int, com.iptv.app.ui.home.HomeViewModel.MovieWatchState> = emptyMap(),
    modifier: Modifier = Modifier
) {
    // Busca elevada para a Home: sobrevive à entrada no detalhe do filme/player
    // (o `when` da Home desmonta esta tela) e só é limpa ao trocar de categoria
    // ou sair do menu Filmes.
    val drawerSelectedRequester = remember { FocusRequester() }
    // Ao entrar na seção, foco vai pro item selecionado do drawer — o
    // usuário pediu pra cair na primeira categoria à esquerda ao descer
    // do menu superior.
    // Reexecuta quando as categorias chegam — com a gaveta ainda vazia o
    // pedido de foco se perdia (ex.: app restaurado) e o controle não
    // navegava em lugar nenhum.
    LaunchedEffect(selectedCategoryId, categories.isNotEmpty()) {
        // Pequeno atraso pra esperar a composição assentar antes de pedir
        // foco — sem isso o requester pode ainda não estar attached.
        kotlinx.coroutines.delay(50)
        runCatching { drawerSelectedRequester.requestFocus() }
    }

    val drawerMemory = com.iptv.app.ui.common.rememberFocusMemory()
    // Memória da grade (#27), compartilhada com a gaveta (→ volta ao último card).
    val gridMemory = com.iptv.app.ui.common.rememberFocusMemory(selectedCategoryId)
    val collapsible = !com.iptv.app.ui.common.rememberTvDim().useTouchUi
    com.iptv.app.ui.common.CollapsibleDrawerLayout(
        collapsible = collapsible,
        collapsedLabel = categories.firstOrNull { it.id == selectedCategoryId }?.name.orEmpty(),
        modifier = modifier,
        drawer = {
            MoviesCategoriesDrawer(
                categories = categories,
                selectedId = selectedCategoryId,
                onSelect = onCategorySelected,
                selectedRequester = drawerSelectedRequester,
                countByCategory = countByCategory,
                memory = drawerMemory,
                onExitRight = { gridMemory.enterTarget() },
                modifier = Modifier.fillMaxSize()
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Busca ocupa toda a largura do header. Botão Filtros foi removido
            // a pedido do usuário; só sort à direita.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp).fillMaxWidth()
            ) {
                LocalFilterField(
                    value = localFilter,
                    onValueChange = onLocalFilterChange,
                    modifier = Modifier.weight(1f)
                )
                SortMenuButton(
                    current = sort,
                    options = SortOption.MOVIE_OPTIONS,
                    onSelect = onSortChange
                )
            }

            if (loading && movies.isEmpty()) {
                com.iptv.app.ui.common.InlineLoading()
                return@Column
            }
            error?.let { ErrorState(message = it, onRetry = onRetry) }

            val needle = localFilter.trim().lowercase()
            val filtered = movies.asSequence()
                .filter { needle.isBlank() || it.name.lowercase().contains(needle) }
                .filter { m ->
                    val af = advancedFilters
                    if (!af.isActive) return@filter true
                    val year = parseYear(m.releaseDate)
                    val yearOk = (af.yearMin == null || (year != null && year >= af.yearMin)) &&
                        (af.yearMax == null || (year != null && year <= af.yearMax))
                    val ratingOk = af.ratingMin == null || m.rating >= af.ratingMin
                    yearOk && ratingOk
                }
                .toList()

            val locked = isCategoryAdult && !isParentalUnlocked
            // Preserva scroll do grid por categoria — ao voltar do detalhe do
            // filme, o usuário cai onde estava em vez de no topo. A key inclui
            // a categoria pra cada uma ter seu próprio "lembrar onde parou".
            var savedFirstIndex by rememberSaveable(selectedCategoryId) { mutableStateOf(0) }
            var savedFirstOffset by rememberSaveable(selectedCategoryId) { mutableStateOf(0) }
            val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState(
                initialFirstVisibleItemIndex = savedFirstIndex,
                initialFirstVisibleItemScrollOffset = savedFirstOffset,
            )
            // Persiste a posição enquanto o usuário rola — assim, mesmo se o
            // composable for desmontado (entrada no detalhe), o rememberSaveable
            // já tem o último valor.
            androidx.compose.runtime.LaunchedEffect(gridState) {
                androidx.compose.runtime.snapshotFlow {
                    gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                }.collect { (idx, off) ->
                    savedFirstIndex = idx
                    savedFirstOffset = off
                }
            }
            // Largura compacta (~95dp) para acomodar muito mais cards na
            // primeira dobra. Em 1080p ainda restam ~1576dp úteis depois do
            // drawer; com 95dp + 8dp de gap cabem ~15-16 colunas e duas
            // linhas inteiras já mostram >8 filmes sem rolar.
            // Volta da gaveta cai no último card focado ou no primeiro visível
            // (#27); sair pela esquerda vai para a categoria atual da gaveta.
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(95.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .restoreFocusFrom(
                        memory = gridMemory,
                        fallbackKey = { com.iptv.app.ui.live.firstFullyVisibleKey(gridState) },
                        onExitLeft = { drawerMemory.enterTarget(selectedCategoryId) }
                    )
            ) {
                items(filtered, key = { it.id }) { m ->
                    Box(Modifier.focusMemoryItem(gridMemory, m.id)) {
                    val mp = movieProgress[m.id]
                    PosterCard(
                        title = m.name,
                        imageUrl = m.posterUrl,
                        locked = locked,
                        fallbackIcon = Icons.Filled.Movie,
                        fillWidth = true,
                        rating = m.rating,
                        watched = mp?.watched == true,
                        progressPercent = mp?.percent?.takeIf { mp.watched.not() && it in 1..99 },
                        onLongClick = {
                            // Long-press OK toca direto, sem detalhe/sinopse.
                            val locked2 = isCategoryAdult && !isParentalUnlocked
                            if (!locked2) {
                                onSetMovieQueue(filtered)
                                onMovieDirectPlay(m)
                            }
                        }
                    ) {
                        onSetMovieQueue(filtered)
                        onMovieClick(m)
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoviesCategoriesDrawer(
    categories: List<Category>,
    selectedId: String,
    onSelect: (String) -> Unit,
    selectedRequester: FocusRequester,
    memory: com.iptv.app.ui.common.FocusMemory,
    onExitRight: (() -> androidx.compose.ui.focus.FocusRequester)? = null,
    countByCategory: Map<String, Int> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var optionsFor by remember { mutableStateOf<Category?>(null) }
    var refocus by remember { mutableStateOf(0) }
    optionsFor?.let { c ->
        com.iptv.app.ui.common.CategoryOptionsDialog(c, pinned = c.pinRank != Int.MAX_VALUE) {
            optionsFor = null
            refocus++
        }
    }
    // Fechou as opções: o foco volta para a gaveta (na categoria mexida ou,
    // se ela sumiu, na selecionada), em vez de cair no menu de cima.
    LaunchedEffect(refocus) {
        if (refocus == 0) return@LaunchedEffect
        kotlinx.coroutines.delay(120)
        runCatching { memory.enterTarget(selectedId).requestFocus() }
    }
    LaunchedEffect(selectedId) {
        val idx = categories.indexOfFirst { it.id == selectedId }
        if (idx >= 0) runCatching { listState.scrollToItem(idx) }
    }
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(
                Icons.Filled.Movie,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.section_movie_categories),
                style = MaterialTheme.typography.titleSmall
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .restoreFocusFrom(memory, fallbackKey = { selectedId }, onExitRight = onExitRight)
        ) {
            lazyListItems(categories, key = { it.id }) { cat ->
                val isSelected = cat.id == selectedId
                com.iptv.app.ui.common.DrawerCategoryItem(
                    name = cat.name,
                    isSelected = isSelected,
                    isAdult = cat.isAdult,
                    count = countByCategory[cat.id],
                    onClick = { onSelect(cat.id) },
                    onLongClick = { optionsFor = cat },
                    pinned = cat.pinRank != Int.MAX_VALUE,
                    modifier = Modifier
                        .focusMemoryItem(memory, cat.id)
                        .then(if (isSelected) Modifier.focusRequester(selectedRequester) else Modifier)
                )
            }
        }
    }
}
