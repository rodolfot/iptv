package com.iptv.app.ui.v5

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.iptv.app.R
import com.iptv.app.ui.player.PlayerArgs
import com.iptv.app.ui.player.PlayerKind
import com.iptv.app.ui.theme.LocalAppPalette
import kotlinx.coroutines.delay

/**
 * Modo carro do modelo Novo (central multimídia): o último canal em destaque
 * com um toque para tocar, favoritos em blocos grandes com o programa da hora,
 * botão de voz grande e a dica do volante. Em movimento com "só áudio ao
 * dirigir" ligado, o aviso aparece e o player toca só o áudio (regra do player).
 */
@Composable
fun V5CarHome(
    onPlay: (PlayerArgs) -> Unit,
    vm: V5HomeViewModel = hiltViewModel()
) {
    val p = LocalAppPalette.current
    val favorites by vm.favoriteChannels.collectAsState()
    val liveNow by vm.liveNow.collectAsState()
    val driving by vm.drivingLocked.collectAsState()
    val voice = com.iptv.app.voice.LocalVoice.current
    val ctx = LocalContext.current
    val fmt = remember { android.text.format.DateFormat.getTimeFormat(ctx) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = System.currentTimeMillis() } }

    // Último canal: o primeiro de "ao vivo agora" que não seja só favorito (já vem ordenado).
    val last = liveNow.firstOrNull()
    val tiles = favorites.ifEmpty { liveNow.drop(1) }.take(12)
    fun play(ch: V5LiveNow) = onPlay(
        PlayerArgs(kind = PlayerKind.LIVE, streamId = ch.channelId, title = ch.name, containerExtension = null, posterUrl = ch.logoUrl, categoryId = ch.categoryId)
    )

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp)) {
        // Painel largo (paisagem, o normal na central): lado a lado.
        // Estreito (retrato): o último canal em cima, compacto, e os blocos embaixo.
        val narrow = maxWidth < 600.dp
        val columns = if (maxWidth < 420.dp) 1 else 2
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                CarNowPanel(last, driving, now, fmt, compact = true, onPlay = { play(it) }, modifier = Modifier.fillMaxWidth())
                CarFavorites(favorites.isEmpty(), tiles, last, voice, columns, vm, onPlay = { play(it) }, modifier = Modifier.weight(1f))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                CarNowPanel(last, driving, now, fmt, compact = false, onPlay = { play(it) }, modifier = Modifier.weight(0.42f).fillMaxHeight())
                CarFavorites(favorites.isEmpty(), tiles, last, voice, columns, vm, onPlay = { play(it) }, modifier = Modifier.weight(0.58f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun CarNowPanel(
    last: V5LiveNow?,
    driving: Boolean,
    now: Long,
    fmt: java.text.DateFormat,
    compact: Boolean,
    onPlay: (V5LiveNow) -> Unit,
    modifier: Modifier
) {
    val p = LocalAppPalette.current
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(p.surface)
            .padding(if (compact) 14.dp else 20.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
    ) {
        if (driving) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(p.primary).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.DirectionsCar, null, tint = p.onPrimary, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.v5_car_moving), color = p.onPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }
        Text(stringResource(R.string.v5_car_last), color = p.textSecondary, style = MaterialTheme.typography.labelLarge)
        if (last != null) {
            val logoSize = if (compact) 72.dp else 96.dp
            @Composable
            fun Info(m: Modifier) = Column(m, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(last.name, color = p.text, style = (if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall).copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                last.show?.let { Text(it, color = p.text.copy(alpha = 0.85f), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                if (last.stopMs > 0) {
                    Text(stringResource(R.string.v5_until, fmt.format(java.util.Date(last.stopMs))), color = p.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    last.percent(now)?.let { V5Progress(it) }
                }
            }
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(logoSize).clip(RoundedCornerShape(16.dp)).background(p.surfaceHigh)) {
                        V5Image(last.logoUrl, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit, fallback = last.name)
                    }
                    Info(Modifier.weight(1f))
                }
                V5Button(stringResource(R.string.v5_car_play), { onPlay(last) }, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, big = true)
            } else {
                Box(Modifier.size(logoSize).clip(RoundedCornerShape(16.dp)).background(p.surfaceHigh)) {
                    V5Image(last.logoUrl, Modifier.fillMaxSize().padding(8.dp), contentScale = ContentScale.Fit, fallback = last.name)
                }
                Info(Modifier)
                Spacer(Modifier.weight(1f))
                V5Button(stringResource(R.string.v5_car_play), { onPlay(last) }, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow, big = true)
            }
        } else if (!compact) {
            Spacer(Modifier.weight(1f))
        }
        Text(stringResource(R.string.v5_car_wheel_hint), color = p.textSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CarFavorites(
    showingRecent: Boolean,
    tiles: List<V5LiveNow>,
    last: V5LiveNow?,
    voice: (() -> Unit)?,
    columns: Int,
    vm: V5HomeViewModel,
    onPlay: (V5LiveNow) -> Unit,
    modifier: Modifier
) {
    val p = LocalAppPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(if (showingRecent) R.string.recent_channels else R.string.tab_favorites),
                color = p.text, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (voice != null) V5Button(stringResource(R.string.v5_car_talk), voice, icon = Icons.Filled.Mic, big = true)
        }
        if (tiles.isEmpty()) {
            Text(stringResource(R.string.v5_car_empty), color = p.textSecondary, style = MaterialTheme.typography.titleMedium)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(tiles, key = { it.channelId }) { ch ->
                val info by produceState(ch, ch.channelId) { value = vm.nowFor(ch.channelId) ?: ch }
                val playing = ch.channelId == last?.channelId
                V5Card(onClick = { onPlay(ch) }, modifier = Modifier.fillMaxWidth().height(96.dp), shape = RoundedCornerShape(16.dp)) {
                    Row(
                        Modifier.fillMaxSize().background(if (playing) p.primaryContainer else p.surface).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(p.surfaceHigh)) {
                            V5Image(ch.logoUrl, Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit, fallback = ch.name)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(ch.name, color = p.text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            info.show?.let { Text(it, color = p.textSecondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                    }
                }
            }
        }
    }
}
