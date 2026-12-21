package com.iptv.app.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.iptv.app.ui.theme.AppThemeId
import com.iptv.app.ui.theme.LocalAppPalette
import com.iptv.app.ui.theme.LocalAppTheme

/**
 * Identidade visual (#53): "TV" num traço só, amarelo sobre índigo. A mesma
 * geometria (coordenadas 0–100) gera os PNGs em `branding/generate-assets.py`
 * e está em `drawable/ic_notification.xml` e no `BrandMark.tsx` do portal.
 */
object Brand {
    val Yellow = Color(0xFFFFC42E)
    val Ink = Color(0xFF1D1638)
    const val WORDMARK = "tarta tv"

    /** Marca da aparência Clássica (4.0, #30). */
    val ClassicTeal = Color(0xFF34D1B6)
    val ClassicSky = Color(0xFF5BC3F5)
    val ClassicViolet = Color(0xFFA67BEB)
    const val CLASSIC_WORDMARK = "Tarta TV"
}

/** Cor do traço da marca na aparência em uso (#55). */
@Composable
@ReadOnlyComposable
fun brandColor(): Color = LocalAppPalette.current.mark

/** Nome escrito na aparência em uso: a Clássica volta ao "Tarta TV" de antes. */
@Composable
@ReadOnlyComposable
fun brandWordmark(): String =
    if (LocalAppTheme.current == AppThemeId.CLASSIC) Brand.CLASSIC_WORDMARK else Brand.WORDMARK

private fun Path.polygon(scale: Float, vararg pts: Float) {
    moveTo(pts[0] * scale, pts[1] * scale)
    var i = 2
    while (i < pts.size) {
        lineTo(pts[i] * scale, pts[i + 1] * scale)
        i += 2
    }
    close()
}

/**
 * Marca da aparência Clássica: o "T" em gradiente turquesa → azul → violeta
 * da 4.0 (#30), recuperado do histórico, num quadrado de [side] px.
 */
private fun DrawScope.drawClassicMark(side: Float, alpha: Float = 1f) {
    val k = side / 100f
    val bar = Path().apply { polygon(k, 15f, 4f, 96f, 4f, 87f, 15f, 6f, 24f) }
    val stem = Path().apply {
        moveTo(39f * k, 18f * k)
        lineTo(62f * k, 14f * k)
        lineTo(59f * k, 82f * k)
        cubicTo(58f * k, 96f * k, 41f * k, 97f * k, 40f * k, 86f * k)
        close()
    }
    val round = Stroke(width = 3.5f * k, join = StrokeJoin.Round, cap = StrokeCap.Round)
    val barBrush = Brush.horizontalGradient(
        listOf(Brand.ClassicTeal, Brand.ClassicSky), startX = 6f * k, endX = 96f * k
    )
    val stemBrush = Brush.verticalGradient(
        listOf(Brand.ClassicSky, Color(0xFF7FA2F0), Brand.ClassicViolet), startY = 14f * k, endY = 96f * k
    )
    drawPath(bar, barBrush, alpha = alpha)
    drawPath(bar, barBrush, alpha = alpha, style = round)
    drawPath(stem, stemBrush, alpha = alpha)
    drawPath(stem, stemBrush, alpha = alpha, style = round)
    drawPath(
        Path().apply { polygon(k, 39f, 18f, 62f, 14f, 61.5f, 24f, 39.5f, 27f) },
        Brush.verticalGradient(
            listOf(Color.Black.copy(alpha = 0.18f * alpha), Color.Transparent), startY = 14f * k, endY = 27f * k
        )
    )
}

/** Marca medida para um quadrado de [side] px, pronta para animar o traço. */
private class MarkPaths(side: Float) {
    private val k = side / 100f
    val stroke = Stroke(width = 14f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)

    /** Travessa do T que desce e sobe no V. */
    private val sweep = path(13f, 29f, 55f, 29f, 70f, 73f, 87f, 29f)
    private val stem = path(34f, 29f, 34f, 73f)
    val full = Path().apply { addPath(sweep); addPath(stem) }

    private val measures = listOf(sweep, stem).map { PathMeasure().apply { setPath(it, false) } }

    /** Trecho do traço entre [from] e [to] (0–1). */
    fun segment(from: Float, to: Float): Path = Path().apply {
        // Trecho mínimo: abaixo disso a ponta redonda viraria um ponto solto.
        if (to - from > 0.04f) measures.forEach { it.getSegment(it.length * from, it.length * to, this, true) }
    }

    private fun path(vararg p: Float) = Path().apply {
        moveTo(p[0] * k, p[1] * k)
        for (i in 2 until p.size step 2) lineTo(p[i] * k, p[i + 1] * k)
    }
}

@Composable
private fun MarkCanvas(size: Dp, modifier: Modifier = Modifier, draw: DrawScope.(MarkPaths) -> Unit) {
    val side = with(androidx.compose.ui.platform.LocalDensity.current) { size.toPx() }
    val paths = remember(side) { MarkPaths(side) }
    Canvas(modifier = modifier.size(size)) { draw(paths) }
}

/** Marca estática. */
@Composable
fun TartaLogoMark(size: Dp, modifier: Modifier = Modifier) {
    if (LocalAppTheme.current == AppThemeId.CLASSIC) {
        Canvas(modifier = modifier.size(size)) { drawClassicMark(this.size.minDimension) }
        return
    }
    val color = brandColor()
    MarkCanvas(size, modifier) { drawPath(it.full, color, style = it.stroke) }
}

/** Animações desligadas nas opções do Android ("Remover animações"). */
@Composable
private fun animationsDisabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        android.provider.Settings.Global.getFloat(
            context.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }
}

/**
 * Logo do menu superior (#37): parado, com um brilho que percorre o traço de
 * vez em quando. Só o Canvas redesenha (o valor é lido na fase de desenho),
 * sem recompor o menu. Com "Remover animações" ligado no sistema, fica parado.
 */
@Composable
fun AnimatedTartaLogo(size: Dp, modifier: Modifier = Modifier) {
    // Clássica: a marca em gradiente, parada (o brilho é do traço da nova).
    if (animationsDisabled() || LocalAppTheme.current == AppThemeId.CLASSIC) {
        TartaLogoMark(size, modifier)
        return
    }
    val cycle = rememberInfiniteTransition(label = "top-logo").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "top-logo-shine"
    )
    val color = brandColor()
    MarkCanvas(size, modifier) {
        drawPath(it.full, color, style = it.stroke)
        // O brilho passa no primeiro quinto do ciclo e descansa no resto.
        val head = cycle.value * 5f * 1.25f
        if (head < 1.25f) {
            drawPath(
                it.segment((head - 0.25f).coerceIn(0f, 1f), head.coerceAtMost(1f)),
                Color.White.copy(alpha = 0.75f),
                style = it.stroke
            )
        }
    }
}

/**
 * Carregamento: o traço da marca se desenha e se apaga em ciclo. Usado na
 * splash, no carregamento do catálogo e enquanto o canal conecta no player.
 */
@Composable
fun BrandLoader(
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    showWordmark: Boolean = true
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val classic = LocalAppTheme.current == AppThemeId.CLASSIC
        if (animationsDisabled()) {
            TartaLogoMark(size)
        } else if (classic) {
            // Clássica: a marca pulsa (o traço da nova não existe nela).
            val pulse = rememberInfiniteTransition(label = "brand-loader").animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
                label = "brand-pulse"
            )
            Canvas(modifier = Modifier.size(size)) { drawClassicMark(this.size.minDimension, pulse.value) }
        } else {
            val color = brandColor()
            val phase = rememberInfiniteTransition(label = "brand-loader").animateFloat(
                initialValue = 0f,
                targetValue = 2f,
                animationSpec = infiniteRepeatable(
                    tween(1900, easing = LinearEasing),
                    RepeatMode.Restart
                ),
                label = "brand-trace"
            )
            MarkCanvas(size) {
                drawPath(it.full, color.copy(alpha = 0.22f), style = it.stroke)
                val p = phase.value
                drawPath(
                    it.segment((p - 1f).coerceAtLeast(0f), p.coerceAtMost(1f)),
                    color,
                    style = it.stroke
                )
            }
        }
        if (showWordmark) {
            Text(
                brandWordmark(),
                color = LocalAppPalette.current.text,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.2f).coerceIn(18f, 34f).sp,
                style = MaterialTheme.typography.headlineSmall
            )
        }
    }
}
