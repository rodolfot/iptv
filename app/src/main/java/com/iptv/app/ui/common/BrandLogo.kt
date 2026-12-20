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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/**
 * Identidade visual (#53): "TV" num traço só, amarelo sobre índigo. A mesma
 * geometria (coordenadas 0–100) gera os PNGs em `branding/generate-assets.py`
 * e está em `drawable/ic_notification.xml` e no `BrandMark.tsx` do portal.
 */
object Brand {
    val Yellow = Color(0xFFFFC42E)
    val Ink = Color(0xFF1D1638)
    const val WORDMARK = "tarta tv"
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
    MarkCanvas(size, modifier) { drawPath(it.full, Brand.Yellow, style = it.stroke) }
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
    if (animationsDisabled()) {
        TartaLogoMark(size, modifier)
        return
    }
    val cycle = rememberInfiniteTransition(label = "top-logo").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart),
        label = "top-logo-shine"
    )
    MarkCanvas(size, modifier) {
        drawPath(it.full, Brand.Yellow, style = it.stroke)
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
        if (animationsDisabled()) {
            TartaLogoMark(size)
        } else {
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
                drawPath(it.full, Brand.Yellow.copy(alpha = 0.22f), style = it.stroke)
                val p = phase.value
                drawPath(
                    it.segment((p - 1f).coerceAtLeast(0f), p.coerceAtMost(1f)),
                    Brand.Yellow,
                    style = it.stroke
                )
            }
        }
        if (showWordmark) {
            Text(
                Brand.WORDMARK,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.2f).coerceIn(18f, 34f).sp,
                style = MaterialTheme.typography.headlineSmall
            )
        }
    }
}
