package com.iptv.app.ui.v5

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.iptv.app.ui.common.rememberLiteMode
import com.iptv.app.ui.theme.LocalAppPalette

/*
 * Peças comuns do modelo de telas Novo (5.0): cartões com foco (anel na cor
 * da aparência e leve aumento, sem aumento no modo leve), destaque grande,
 * cartões com barra de progresso, fileiras e pílulas. Tudo responde a toque,
 * D-pad e OK — a mesma peça serve TV, celular e central multimídia.
 */

/** Cartão focável e tocável: anel de foco + aumento de 4% (sem animação no modo leve). */
@Composable
fun V5Card(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    onFocus: (Boolean) -> Unit = {},
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    val p = LocalAppPalette.current
    val lite = rememberLiteMode()
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused && !lite) 1.04f else 1f, label = "v5card")
    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .border(if (focused) 3.dp else 0.dp, if (focused) p.primary else Color.Transparent, shape)
            .onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) }
            .clickable(onClick = onClick)
    ) { content(focused) }
}

/** Imagem com fundo da aparência enquanto carrega ou quando não há imagem. */
@Composable
fun V5Image(url: String?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, fallback: String? = null) {
    val p = LocalAppPalette.current
    Box(modifier.background(Brush.linearGradient(listOf(p.surfaceVariant, p.primaryContainer)))) {
        if (!url.isNullOrBlank()) {
            AsyncImage(model = url, contentDescription = null, contentScale = contentScale, modifier = Modifier.fillMaxSize())
        } else if (!fallback.isNullOrBlank()) {
            Text(
                fallback.take(2).uppercase(),
                color = p.text.copy(alpha = 0.7f),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/** Barra fina de progresso (0–100). */
@Composable
fun V5Progress(percent: Int, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    val p = LocalAppPalette.current
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(p.text.copy(alpha = 0.18f))) {
        Box(
            Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).fillMaxHeight()
                .clip(RoundedCornerShape(50)).background(p.primary)
        )
    }
}

/** Selo pequeno ("Novo", "Ao vivo", "5.1"). */
@Composable
fun V5Badge(text: String, modifier: Modifier = Modifier, filled: Boolean = true, color: Color? = null) {
    val p = LocalAppPalette.current
    val c = color ?: p.primary
    Text(
        text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = if (filled) p.onPrimary else p.textSecondary,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .then(if (filled) Modifier.background(c) else Modifier.border(1.dp, p.border, RoundedCornerShape(4.dp)))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** Botão em pílula: cheio (ação principal) ou translúcido. */
@Composable
fun V5Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    big: Boolean = false
) {
    val p = LocalAppPalette.current
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        primary -> p.primary
        focused -> p.text
        else -> p.text.copy(alpha = 0.14f)
    }
    val fg = when {
        primary -> p.onPrimary
        focused -> p.background
        else -> p.text
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(if (focused && primary) 3.dp else 0.dp, if (focused && primary) p.text else Color.Transparent, RoundedCornerShape(50))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = if (big) 26.dp else 18.dp, vertical = if (big) 14.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(if (big) 24.dp else 18.dp))
        Text(text, color = fg, style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Pílula de menu / filtro / temporada. */
@Composable
fun V5Pill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val p = LocalAppPalette.current
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        selected -> p.primary
        focused -> p.text.copy(alpha = 0.22f)
        else -> Color.Transparent
    }
    val fg = if (selected) p.onPrimary else if (focused) p.text else p.textSecondary
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .border(if (focused) 2.dp else 0.dp, if (focused) p.text else Color.Transparent, RoundedCornerShape(50))
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Fileira com título; o conteúdo é uma LazyRow. */
@Composable
fun V5Row(
    title: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 0.dp,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val p = LocalAppPalette.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = p.text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
            trailing?.invoke(this)
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 6.dp),
            content = content
        )
    }
}

/** Cartão 16:9 de "Continuar assistindo": imagem, título, detalhe e progresso. */
@Composable
fun V5ProgressCard(
    title: String,
    meta: String,
    imageUrl: String?,
    percent: Int,
    onClick: () -> Unit,
    width: Dp = 220.dp,
    onFocus: (Boolean) -> Unit = {}
) {
    val p = LocalAppPalette.current
    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        V5Card(onClick = onClick, onFocus = onFocus, modifier = Modifier.fillMaxWidth().height(width * 9 / 16)) {
            V5Image(imageUrl, Modifier.fillMaxSize(), fallback = title)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.75f))))
            V5Progress(percent, Modifier.align(Alignment.BottomCenter).padding(8.dp))
        }
        Text(title, color = p.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(meta, color = p.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Cartão de canal "ao vivo agora": logo, canal, programa e quanto já passou. */
@Composable
fun V5LiveCard(
    channel: String,
    logoUrl: String?,
    show: String?,
    endsAt: String?,
    percent: Int?,
    onClick: () -> Unit,
    width: Dp = 220.dp,
    onFocus: (Boolean) -> Unit = {}
) {
    val p = LocalAppPalette.current
    V5Card(onClick = onClick, onFocus = onFocus, modifier = Modifier.width(width).height(96.dp)) {
        Row(
            Modifier.fillMaxSize().background(p.surface).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(p.surfaceHigh)) {
                V5Image(logoUrl, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit, fallback = channel)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFFF4D4D)))
                    Text(
                        // Sem guia: "Ao Vivo" em cima e o canal embaixo, em vez do nome duas vezes.
                        when {
                            show == null -> androidx.compose.ui.res.stringResource(com.iptv.app.R.string.tab_live)
                            endsAt != null -> "$channel · $endsAt"
                            else -> channel
                        },
                        color = p.textSecondary, style = MaterialTheme.typography.labelSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    show ?: channel, color = p.text, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp
                )
                if (percent != null) V5Progress(percent, height = 3.dp)
            }
        }
    }
}

/** Avatar redondo com a inicial do perfil. */
@Composable
fun V5Avatar(name: String, size: Dp = 36.dp, color: Color? = null, modifier: Modifier = Modifier) {
    val p = LocalAppPalette.current
    Box(
        modifier.size(size).clip(CircleShape).background(color ?: p.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase().ifEmpty { "?" },
            color = p.text,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold)
        )
    }
}

/** Cores para avatares de perfil (estáveis pelo índice). */
val V5AvatarColors = listOf(
    Color(0xFF3A6FD8), Color(0xFFD8573A), Color(0xFF2E9C6A), Color(0xFF9B4DD8),
    Color(0xFFD89B2E), Color(0xFF2E8FA6), Color(0xFFC23E7A), Color(0xFF6B7A8F)
)

/** Minutos restantes como texto curto ("12 min", "1h 10"). */
fun v5Remaining(positionMs: Long, durationMs: Long): String? {
    if (durationMs <= 0 || positionMs <= 0) return null
    return v5Duration(durationMs - positionMs)
}

/** Duração curta ("12 min", "1h 10"). */
fun v5Duration(ms: Long): String {
    val min = (ms / 60_000L).coerceAtLeast(1)
    return if (min >= 60) "${min / 60}h ${"%02d".format(min % 60)}" else "$min min"
}

/**
 * Layout de celular: celular, ou tablet de toque em pé (tela estreita), onde o
 * layout de TV deixaria a coluna de texto espremida.
 */
@Composable
fun v5Compact(): Boolean {
    val dim = com.iptv.app.ui.common.rememberTvDim()
    return dim.formFactor == com.iptv.app.ui.common.FormFactor.Phone ||
        (dim.useTouchUi && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 700)
}
