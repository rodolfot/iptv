package com.iptv.app.ui.v5

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.iptv.app.R
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import com.iptv.app.data.cache.ContentGuard
import com.iptv.app.data.db.FavoriteDao
import com.iptv.app.data.db.LiveCacheDao
import com.iptv.app.data.db.LiveHistoryDao
import com.iptv.app.data.epg.EpgRepository
import com.iptv.app.data.prefs.CurrentProfile
import com.iptv.app.domain.model.ContentType
import com.iptv.app.ui.common.rememberTvDim
import com.iptv.app.ui.player.LiveNav
import com.iptv.app.ui.theme.LocalAppPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ícone do botão do mini-guia (toque). */
val V5GuideIcon = Icons.AutoMirrored.Filled.List

/** Linha do mini-guia: canal, programa da hora e o próximo. */
data class GuideRow(
    val streamId: Int,
    val name: String,
    val num: Int?,
    val logoUrl: String?,
    val now: String? = null,
    val nowStart: Long = 0,
    val nowStop: Long = 0,
    val next: String? = null,
    val nextStart: Long = 0
)

enum class GuideTab { CATEGORY, FAVORITES, RECENT }

@HiltViewModel
class V5MiniGuideViewModel @Inject constructor(
    private val liveCache: LiveCacheDao,
    private val favoriteDao: FavoriteDao,
    private val liveHistoryDao: LiveHistoryDao,
    private val epg: EpgRepository,
    private val guard: ContentGuard,
    private val currentProfile: CurrentProfile
) : ViewModel() {
    private val _rows = MutableStateFlow<List<GuideRow>>(emptyList())
    val rows = _rows.asStateFlow()

    fun load(tab: GuideTab, siblings: List<LiveNav>) {
        viewModelScope.launch {
            val pid = currentProfile.id()
            val rules = guard.rules()
            val base: List<LiveNav> = when (tab) {
                GuideTab.CATEGORY -> siblings
                GuideTab.FAVORITES -> favoriteDao.observeByType(pid, ContentType.LIVE).first()
                    .filter { rules.isVisible(ContentType.LIVE, it.categoryId) }
                    .map { LiveNav(it.itemId, it.name) }
                GuideTab.RECENT -> liveHistoryDao.observeRecent(pid, limit = 30).first()
                    .filter { rules.isVisible(ContentType.LIVE, it.categoryId) }
                    .map { LiveNav(it.channelId, it.name) }
            }
            val entities = base.associate { it.streamId to liveCache.getById(it.streamId) }
            val first = base.map { n ->
                val e = entities[n.streamId]
                GuideRow(n.streamId, n.name, e?.num, e?.logoUrl)
            }
            _rows.value = first
            // Guia (agora e a seguir) dos canais com EPG; no máximo 900 por consulta.
            val now = System.currentTimeMillis()
            val epgIds = base.mapNotNull { entities[it.streamId]?.epgChannelId?.takeIf { id -> id.isNotBlank() } }.distinct().take(900)
            val progs = runCatching { epg.rangeForChannels(epgIds, now, now + 6 * 3600_000L) }.getOrDefault(emptyMap())
            _rows.value = first.map { r ->
                val list = entities[r.streamId]?.epgChannelId?.let { progs[it] }.orEmpty()
                val cur = list.firstOrNull { now in it.startMs until it.stopMs }
                val nxt = list.firstOrNull { it.startMs >= (cur?.stopMs ?: now) }
                r.copy(now = cur?.title, nowStart = cur?.startMs ?: 0, nowStop = cur?.stopMs ?: 0, next = nxt?.title, nextStart = nxt?.startMs ?: 0)
            }
        }
    }
}

/**
 * Mini-guia do Ao Vivo no modelo Novo: painel à esquerda, por cima do vídeo
 * (que continua tocando), com o canal da vez em destaque, o programa de agora
 * com a barra de progresso e o próximo. Abas: categoria atual, favoritos e
 * recentes. OK troca de canal; Voltar ou → fecha.
 */
@Composable
fun V5LiveMiniGuide(
    currentStreamId: Int,
    siblings: List<LiveNav>,
    categoryName: String?,
    onPick: (siblings: List<LiveNav>, index: Int) -> Unit,
    onClose: () -> Unit,
    vm: V5MiniGuideViewModel = hiltViewModel()
) {
    val p = LocalAppPalette.current
    val dim = rememberTvDim()
    val ctx = LocalContext.current
    val fmt = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
    var tab by remember { mutableStateOf(GuideTab.CATEGORY) }
    val rows by vm.rows.collectAsState()
    LaunchedEffect(tab, siblings) { vm.load(tab, siblings) }
    BackHandler(onBack = onClose)

    val listState = rememberLazyListState()
    val currentFocus = remember { FocusRequester() }
    val currentIndex = rows.indexOfFirst { it.streamId == currentStreamId }
    var focusedOnce by remember(tab) { mutableStateOf(false) }
    LaunchedEffect(rows.isNotEmpty(), tab) {
        if (rows.isEmpty() || focusedOnce) return@LaunchedEffect
        val idx = currentIndex.coerceAtLeast(0)
        listState.scrollToItem((idx - 3).coerceAtLeast(0))
        delay(30)
        runCatching { currentFocus.requestFocus() }
        focusedOnce = true
    }
    val now = System.currentTimeMillis()

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.94f), 0.45f to Color.Black.copy(alpha = 0.85f), 0.7f to Color.Transparent))
            .clickable(onClick = onClose, indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() })
    ) {
        Column(
            Modifier
                .fillMaxHeight()
                .width(if (dim.useTouchUi) 380.dp else 520.dp)
                .safeDrawingPadding()
                .padding(start = dim.ScreenPadding, top = 20.dp, bottom = 12.dp, end = 12.dp)
                .pointerInput(Unit) { detectTapGestures { } }
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.key == Key.DirectionRight) { onClose(); true } else false
                },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val tabs = listOf(
                GuideTab.CATEGORY to (categoryName ?: stringResource(R.string.filter_channels)),
                GuideTab.FAVORITES to stringResource(R.string.tab_favorites),
                GuideTab.RECENT to stringResource(R.string.recent_channels)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(tabs) { _, (t, label) ->
                    V5Pill(label, selected = t == tab, onClick = { tab = t })
                }
            }
            if (rows.isEmpty()) {
                Text(stringResource(R.string.favorites_empty), color = p.textSecondary, modifier = Modifier.padding(8.dp))
            }
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(rows, key = { _, r -> r.streamId }) { i, r ->
                    GuideRowItem(
                        r, current = r.streamId == currentStreamId, now = now, fmt = fmt,
                        modifier = if (i == currentIndex.coerceAtLeast(0)) Modifier.focusRequester(currentFocus) else Modifier,
                        onClick = {
                            val list = if (tab == GuideTab.CATEGORY) siblings else rows.map { LiveNav(it.streamId, it.name) }
                            val idx = list.indexOfFirst { it.streamId == r.streamId }
                            if (idx >= 0) onPick(list, idx)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideRowItem(
    r: GuideRow,
    current: Boolean,
    now: Long,
    fmt: java.text.DateFormat,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val p = LocalAppPalette.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                when {
                    focused -> p.text.copy(alpha = 0.18f)
                    current -> p.primary.copy(alpha = 0.16f)
                    else -> Color.Transparent
                }
            )
            .border(if (focused) 2.dp else 0.dp, if (focused) p.primary else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            r.num?.toString() ?: "", color = if (current) p.primary else p.textSecondary,
            style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(34.dp), maxLines = 1
        )
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(p.surfaceHigh)) {
            V5Image(r.logoUrl, Modifier.fillMaxSize().padding(3.dp), contentScale = ContentScale.Fit, fallback = r.name)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                r.name, color = p.text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (current) FontWeight.Bold else FontWeight.Normal),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (r.now != null) {
                Text(r.now, color = p.text.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (r.nowStop > r.nowStart) {
                    V5Progress((((now - r.nowStart) * 100) / (r.nowStop - r.nowStart)).toInt(), Modifier.padding(vertical = 2.dp), height = 3.dp)
                }
            }
            if (r.next != null) {
                Text(
                    "${fmt.format(java.util.Date(r.nextStart))} · ${r.next}", color = p.textSecondary,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
