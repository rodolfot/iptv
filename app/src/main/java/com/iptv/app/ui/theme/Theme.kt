package com.iptv.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme as M3MaterialTheme
import androidx.compose.material3.Shapes as M3Shapes
import androidx.compose.material3.Typography as M3Typography
import androidx.compose.material3.darkColorScheme as m3DarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Shapes
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

/** Esquema da TV para a aparência (#55). */
@OptIn(ExperimentalTvMaterial3Api::class)
private fun tvColors(c: AppPalette) = darkColorScheme(
    primary = c.primary,
    onPrimary = c.onPrimary,
    primaryContainer = c.primaryContainer,
    onPrimaryContainer = c.text,
    secondary = c.secondary,
    onSecondary = c.onSecondary,
    secondaryContainer = c.secondaryContainer,
    onSecondaryContainer = c.text,
    background = c.background,
    onBackground = c.text,
    surface = c.surface,
    onSurface = c.text,
    surfaceVariant = c.surfaceVariant,
    onSurfaceVariant = c.textSecondary,
    border = c.border,
    borderVariant = c.borderVariant
)

@OptIn(ExperimentalTvMaterial3Api::class)
private val IptvTypography = Typography(
    // Escala compacta para TV: títulos e textos de corpo menores para
    // aproveitar a tela (fonte grande demais desperdiçava espaço), menu
    // superior mantido em 12sp (labelMedium) e a menor fonte do app (11sp)
    // reservada a sinopse/descrição — textos longos. Antes havia rótulos em
    // 10sp, menores que a própria sinopse, e corpo/títulos em 18–22sp.
    displayLarge = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold),
    displayMedium = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 14.sp),
    bodyMedium = TextStyle(fontSize = 13.sp),
    // Sinopse, descrição de canal/programa e metadados longos. É o menor
    // tamanho do app — nada fica abaixo dele.
    bodySmall = TextStyle(fontSize = 11.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    // Menu superior (abas) — tamanho aprovado pelo usuário, não mexer.
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@OptIn(ExperimentalTvMaterial3Api::class)
private val IptvShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

// Parallel Material3 (non-TV) color scheme so any `androidx.compose.material3`
// component used on phones (FilledTonalButton, Snackbar, OutlinedTextField,
// AlertDialog…) renders against the same dark palette. Without this they fall
// back to the default light theme and show up as near-white pills on top of
// our dark surfaces.
private fun m3Colors(c: AppPalette) = m3DarkColorScheme(
    primary = c.primary,
    onPrimary = c.onPrimary,
    primaryContainer = c.primaryContainer,
    onPrimaryContainer = c.text,
    secondary = c.secondary,
    onSecondary = c.onSecondary,
    secondaryContainer = c.secondaryContainer,
    onSecondaryContainer = c.text,
    background = c.background,
    onBackground = c.text,
    surface = c.surface,
    onSurface = c.text,
    surfaceVariant = c.surfaceVariant,
    onSurfaceVariant = c.textSecondary,
    // Fundo de diálogos, menus e barras do material3 (o padrão é cinza).
    surfaceContainerLowest = c.background,
    surfaceContainerLow = c.surface,
    surfaceContainer = c.surface,
    surfaceContainerHigh = c.surfaceHigh,
    surfaceContainerHighest = c.surfaceVariant,
    outline = c.border.copy(alpha = (c.border.alpha + 0.13f).coerceAtMost(1f)),
    outlineVariant = c.borderVariant
)

private val IptvTypographyM3 = M3Typography(
    displayLarge = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold),
    displayMedium = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 14.sp),
    bodyMedium = TextStyle(fontSize = 13.sp),
    // Sinopse, descrição de canal/programa e metadados longos. É o menor
    // tamanho do app — nada fica abaixo dele.
    bodySmall = TextStyle(fontSize = 11.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    // Menu superior (abas) — tamanho aprovado pelo usuário, não mexer.
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

private val IptvShapesM3 = M3Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun IptvTheme(theme: AppThemeId = AppThemeId.NEW, content: @Composable () -> Unit) {
    val palette = AppPalettes.of(theme)
    val tv = remember(theme) { tvColors(palette) }
    val m3 = remember(theme) { m3Colors(palette) }
    // Wrap with both Material3 themes so screens can mix tv.material3 and
    // material3 components without one of them flipping to the default light
    // palette mid-screen.
    CompositionLocalProvider(LocalAppTheme provides theme, LocalAppPalette provides palette) {
        M3MaterialTheme(
            colorScheme = m3,
            typography = IptvTypographyM3,
            shapes = IptvShapesM3
        ) {
            MaterialTheme(
                colorScheme = tv,
                typography = IptvTypography,
                shapes = IptvShapes,
                content = content
            )
        }
    }
}
