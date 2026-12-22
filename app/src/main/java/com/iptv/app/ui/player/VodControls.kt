package com.iptv.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.iptv.app.R

/**
 * Controles de filme e episódio: uma barra só, desenhada pelo app (no lugar
 * do controlador do Media3), com o mesmo tamanho para todos os botões.
 * Funciona pelo toque, pelo D-pad do controle e pelas teclas de mídia do
 * volante (estas chegam pelo PlayerScreen e usam as mesmas ações).
 *
 * Em cima: Voltar, título (série + "T1E2 • episódio") e voz. No meio:
 * anterior · −10 s · play/pausa · +10 s · próximo. Embaixo: barra de tempo
 * (←/→ com ela focada avançam ou voltam; no toque, toque ou arraste) e os
 * atalhos "Áudio e legendas" e "Mais opções".
 */
@Composable
fun VodControls(
    player: Player,
    title: String,
    subtitle: String?,
    isPlaying: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    isEpisode: Boolean,
    compact: Boolean,
    playFocus: FocusRequester,
    onBack: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onTracks: () -> Unit,
    onOptions: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    badge: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val small = if (compact) 48.dp else 56.dp
    val big = if (compact) 64.dp else 76.dp
    val edge = if (compact) 12.dp else 32.dp
    Box(
        modifier = modifier
            .fillMaxSize()
            .onFocusChanged { onFocusChanged(it.hasFocus) }
    ) {
        // Degradês em cima e embaixo: botões legíveis sobre qualquer imagem.
        Box(
            Modifier.fillMaxWidth().height(160.dp).align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
        )
        Box(
            Modifier.fillMaxWidth().height(220.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000))))
        )

        // --- Topo: Voltar + título + voz ---
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(com.iptv.app.ui.common.LocalOverscanPadding.current)
                .padding(horizontal = edge, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ControlButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), small, onBack)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            badge()
            com.iptv.app.voice.LocalVoice.current?.let { start ->
                ControlButton(Icons.Filled.Mic, stringResource(R.string.voice_button), small, start)
            }
        }

        // --- Centro: anterior · −10 · play · +10 · próximo ---
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 28.dp)
        ) {
            val prevLabel = stringResource(if (isEpisode) R.string.player_prev_episode else R.string.player_prev_movie)
            val nextLabel = stringResource(if (isEpisode) R.string.player_next_episode else R.string.player_next_movie)
            // Sem anterior/próximo o lugar fica vazio: o play não sai do centro.
            if (hasPrevious) ControlButton(Icons.Filled.SkipPrevious, prevLabel, small, onPrevious)
            else Spacer(Modifier.size(small))
            ControlButton(Icons.Filled.Replay10, stringResource(R.string.player_back_10), small, { onSeekBy(-SEEK_STEP_MS) })
            ControlButton(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                big,
                onPlayPause,
                modifier = Modifier.focusRequester(playFocus)
            )
            ControlButton(Icons.Filled.Forward10, stringResource(R.string.player_forward_10), small, { onSeekBy(SEEK_STEP_MS) })
            if (hasNext) ControlButton(Icons.Filled.SkipNext, nextLabel, small, onNext)
            else Spacer(Modifier.size(small))
        }

        // --- Base: barra de tempo + atalhos ---
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(com.iptv.app.ui.common.LocalOverscanPadding.current)
                .padding(horizontal = edge, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            var position by remember { mutableLongStateOf(player.currentPosition) }
            var duration by remember { mutableLongStateOf(player.duration.coerceAtLeast(0L)) }
            var buffered by remember { mutableLongStateOf(player.bufferedPosition) }
            LaunchedEffect(player) {
                while (true) {
                    position = player.currentPosition
                    duration = player.duration.coerceAtLeast(0L)
                    buffered = player.bufferedPosition
                    kotlinx.coroutines.delay(250)
                }
            }
            SeekBar(
                position = position,
                buffered = buffered,
                duration = duration,
                onSeekBy = onSeekBy,
                onSeekTo = { onSeekTo(it); position = it },
                label = stringResource(R.string.player_seek_bar)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    formatTime(position) + if (duration > 0) "  /  " + formatTime(duration) else "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
                Spacer(Modifier.weight(1f))
                PillButton(Icons.Filled.Subtitles, stringResource(R.string.player_audio_subtitles), compact, onTracks)
                PillButton(Icons.Filled.Tune, stringResource(R.string.player_more_options), compact, onOptions)
            }
        }
    }
}

/** Botão redondo dos controles: foco destacado (cor do tema e leve zoom). */
@Composable
private fun ControlButton(
    icon: ImageVector,
    label: String,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(size)
            .scale(if (focused) 1.12f else 1f)
            .clip(CircleShape)
            .background(if (focused) primary else Color(0x33FFFFFF))
            .border(1.dp, Color(0x33FFFFFF), CircleShape)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (focused) MaterialTheme.colorScheme.onPrimary else Color.White,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

/** Atalho com ícone e nome (Áudio e legendas, Mais opções). */
@Composable
private fun PillButton(icon: ImageVector, label: String, compact: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val primary = MaterialTheme.colorScheme.primary
    val fg = if (focused) MaterialTheme.colorScheme.onPrimary else Color.White
    Row(
        modifier = Modifier
            .height(if (compact) 40.dp else 48.dp)
            .clip(RoundedCornerShape(50))
            .background(if (focused) primary else Color(0x33FFFFFF))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

/**
 * Barra de tempo: focável pelo controle (←/→ voltam/avançam 10 s) e pelo
 * toque (toque ou arraste até o ponto desejado).
 */
@Composable
private fun SeekBar(
    position: Long,
    buffered: Long,
    duration: Long,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    label: String
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val primary = MaterialTheme.colorScheme.primary
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .semantics { contentDescription = label }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> { onSeekBy(-SEEK_STEP_MS); true }
                    Key.DirectionRight -> { onSeekBy(SEEK_STEP_MS); true }
                    else -> false
                }
            }
            .focusable(interactionSource = source)
            .pointerInput(duration) {
                if (duration <= 0) return@pointerInput
                detectTapGestures { o -> onSeekTo((o.x / size.width).coerceIn(0f, 1f).times(duration).toLong()) }
            }
            .pointerInput(duration) {
                if (duration <= 0) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        dragFraction?.let { onSeekTo((it * duration).toLong()) }
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null },
                    onHorizontalDrag = { change, _ ->
                        dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val frac = dragFraction ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
        val buf = if (duration > 0) (buffered.toFloat() / duration).coerceIn(0f, 1f) else 0f
        val track = if (focused) 8.dp else 5.dp
        Box(Modifier.fillMaxWidth().height(track).clip(RoundedCornerShape(50)).background(Color(0x40FFFFFF)))
        Box(Modifier.width(maxWidth * buf).height(track).clip(RoundedCornerShape(50)).background(Color(0x66FFFFFF)))
        Box(Modifier.width(maxWidth * frac).height(track).clip(RoundedCornerShape(50)).background(primary))
        val knob = if (focused) 22.dp else 14.dp
        Box(
            Modifier
                .offset(x = (maxWidth * frac - knob / 2).coerceAtLeast(0.dp))
                .size(knob)
                .clip(CircleShape)
                .background(if (focused) Color.White else primary)
        )
    }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
