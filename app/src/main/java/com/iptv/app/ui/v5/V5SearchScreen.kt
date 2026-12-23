package com.iptv.app.ui.v5

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.iptv.app.R
import com.iptv.app.ui.common.FormFactor
import com.iptv.app.ui.common.rememberTvDim
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import com.iptv.app.ui.search.SearchFilter
import com.iptv.app.ui.search.SearchViewModel
import com.iptv.app.ui.theme.LocalAppPalette

/**
 * Busca do modelo Novo: um campo grande com o microfone ao lado (voz segue
 * a regra do Premium do VoiceHost), sugestões das buscas recentes e os
 * resultados agrupados em "Ao vivo" (com o programa da hora) e "Séries e
 * filmes". Mesmo ViewModel e mesmos filtros de conteúdo do Legado.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun V5SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    filter: SearchFilter,
    onFilterChange: (SearchFilter) -> Unit,
    onPlay: (PlayerArgs) -> Unit,
    onOpenMovie: (PlayerArgs) -> Unit,
    onOpenSeries: (id: Int, title: String, cover: String?) -> Unit,
    vm: SearchViewModel = hiltViewModel(),
    homeVm: V5HomeViewModel = hiltViewModel()
) {
    val p = LocalAppPalette.current
    val dim = rememberTvDim()
    val phone = dim.formFactor == FormFactor.Phone
    val state by vm.state.collectAsState()
    val history by vm.history.collectAsState()
    val voice = com.iptv.app.voice.LocalVoice.current
    LaunchedEffect(Unit) { vm.loadCatalog() }
    LaunchedEffect(query, filter) { vm.onQueryChanged(query, filter) }

    val r = state.results
    val vod = remember(r) {
        r.series.map { VodHit(true, it.id, it.name, it.coverUrl, it.releaseDate?.take(4), null, it.categoryId) } +
            r.movies.map { VodHit(false, it.id, it.name, it.posterUrl, it.releaseDate?.take(4), it.containerExtension, it.categoryId) }
    }
    val total = r.channels.size + vod.size
    val searching = query.trim().length >= 2
    val ctx = LocalContext.current
    val fmt = remember { android.text.format.DateFormat.getTimeFormat(ctx) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = dim.ScreenPadding, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                V5SearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    enabled = state.catalogReady,
                    onSubmit = {
                        val term = query.trim()
                        if (term.length >= 2 && (state.results.channels.isNotEmpty() || state.results.movies.isNotEmpty() || state.results.series.isNotEmpty()))
                            vm.rememberSearch(term)
                    },
                    modifier = Modifier.weight(1f)
                )
                if (voice != null) V5IconButton(Icons.Filled.Mic, stringResource(R.string.voice_button), voice)
                if (searching && !phone) {
                    Text(stringResource(R.string.v5_results_count, total), color = p.textSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                V5Pill(stringResource(R.string.filter_all), filter == SearchFilter.ALL, { onFilterChange(SearchFilter.ALL) })
                V5Pill(stringResource(R.string.filter_channels), filter == SearchFilter.LIVE, { onFilterChange(SearchFilter.LIVE) })
                V5Pill(stringResource(R.string.filter_movies), filter == SearchFilter.MOVIE, { onFilterChange(SearchFilter.MOVIE) })
                V5Pill(stringResource(R.string.filter_series), filter == SearchFilter.SERIES, { onFilterChange(SearchFilter.SERIES) })
            }
        }
        when {
            state.loadingCatalog -> item {
                Text(stringResource(R.string.loading_catalog), color = p.textSecondary)
            }
            !searching -> item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (history.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.v5_suggestions), color = p.text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            V5Pill(stringResource(R.string.search_history_clear), false, { vm.clearHistory() })
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            history.take(12).forEach { h -> V5Pill(h, false, { onQueryChange(h) }, icon = Icons.Filled.History) }
                        }
                    }
                    Text(stringResource(R.string.v5_search_tip), color = p.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    if (voice != null) Text(stringResource(R.string.v5_voice_hint), color = p.textSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
            total == 0 -> item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 20.dp)) {
                    Text(stringResource(R.string.empty_search_no_results_title), color = p.text, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.empty_search_no_results_message), color = p.textSecondary)
                }
            }
            else -> {
                if (r.channels.isNotEmpty()) item {
                    V5Row(stringResource(R.string.v5_live_count, r.channels.size)) {
                        items(r.channels.take(40), key = { it.id }) { ch ->
                            val now by produceState<V5LiveNow?>(null, ch.id) { value = homeVm.nowFor(ch.id) }
                            V5LiveCard(
                                channel = ch.name,
                                logoUrl = ch.logoUrl,
                                show = now?.show,
                                endsAt = now?.stopMs?.takeIf { it > 0 }?.let { stringResource(R.string.v5_until, fmt.format(java.util.Date(it))) },
                                percent = now?.percent(System.currentTimeMillis()),
                                width = if (phone) 240.dp else 280.dp,
                                onClick = {
                                    vm.rememberSearch(query.trim())
                                    onPlay(PlayerArgs(kind = PlayerKind.LIVE, streamId = ch.id, title = ch.name, containerExtension = null, posterUrl = ch.logoUrl, categoryId = ch.categoryId))
                                }
                            )
                        }
                    }
                }
                if (vod.isNotEmpty()) item {
                    V5Row(stringResource(R.string.v5_vod_count, vod.size)) {
                        items(vod.take(80), key = { (if (it.series) "s" else "m") + it.id }) { v ->
                            val w = if (phone) 108.dp else 130.dp
                            Column(Modifier.width(w), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                V5Card(
                                    onClick = {
                                        vm.rememberSearch(query.trim())
                                        if (v.series) onOpenSeries(v.id, v.name, v.image)
                                        else onOpenMovie(PlayerArgs(kind = PlayerKind.MOVIE, streamId = v.id, title = v.name, containerExtension = v.ext, posterUrl = v.image, categoryId = v.categoryId))
                                    },
                                    modifier = Modifier.width(w).height(w * 3 / 2)
                                ) {
                                    val img = rememberArtwork(v.image, (if (v.series) "s" else "m") + v.id) {
                                        if (v.series) series(v.name, v.year) else movie(v.name, v.year, v.id, v.ext)
                                    }
                                    V5Image(img, Modifier.fillMaxSize(), fallback = v.name)
                                }
                                Text(v.name, color = p.text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    stringResource(if (v.series) R.string.v5_series else R.string.v5_movie) + (v.year?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                    color = p.textSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class VodHit(
    val series: Boolean,
    val id: Int,
    val name: String,
    val image: String?,
    val year: String?,
    val ext: String?,
    val categoryId: String?
)

/**
 * Campo de busca amigável ao controle: o foco sozinho não abre o teclado;
 * OK/toque entra na edição, Voltar/Concluir sai e devolve o foco ao campo.
 */
@Composable
private fun V5SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    enabled: Boolean,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalAppPalette.current
    var editing by remember { mutableStateOf(false) }
    var wasEditing by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val editorFocus = remember { FocusRequester() }
    val displayFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(editing) {
        if (editing) {
            runCatching { editorFocus.requestFocus() }
            keyboard?.show()
        } else {
            keyboard?.hide()
            onSubmit()
            if (wasEditing) runCatching { displayFocus.requestFocus() }
        }
        wasEditing = editing
    }
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .height(52.dp)
            .clip(shape)
            .background(p.surface)
            .border(2.dp, if (editing || focused) p.primary else p.border, shape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, null, tint = p.textSecondary, modifier = Modifier.padding(end = 10.dp).size(22.dp))
        val hint = stringResource(if (enabled) R.string.search_hint else R.string.loading_catalog)
        if (editing) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                enabled = enabled,
                singleLine = true,
                cursorBrush = SolidColor(p.primary),
                textStyle = TextStyle(color = p.text, fontSize = 18.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { editing = false }, onDone = { editing = false }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(editorFocus)
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.Back, Key.Escape -> { editing = false; true }
                            else -> false
                        }
                    },
                decorationBox = { inner ->
                    if (query.isEmpty()) Text(hint, color = p.textSecondary, fontSize = 18.sp)
                    inner()
                }
            )
        } else {
            Text(
                query.ifEmpty { hint },
                color = if (query.isEmpty()) p.textSecondary else p.text,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(displayFocus)
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> if (enabled) { editing = true; true } else false
                            else -> false
                        }
                    }
                    .clickable(enabled = enabled) { editing = true }
            )
        }
    }
}

