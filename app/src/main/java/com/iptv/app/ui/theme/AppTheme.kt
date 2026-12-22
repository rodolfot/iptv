package com.iptv.app.ui.theme

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.iptv.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aparências do app (#55). Nova e Clássica são gratuitas; as demais fazem
 * parte do Premium. Só cores e marca dentro do app: o ícone na tela inicial
 * do aparelho é sempre o mesmo.
 */
enum class AppThemeId(@StringRes val label: Int, val premium: Boolean) {
    NEW(R.string.theme_new, false),
    CLASSIC(R.string.theme_classic, false),
    HIGH_CONTRAST(R.string.theme_high_contrast, true),
    NEUTRAL(R.string.theme_neutral, true)
}

/** Cores de uma aparência. Os esquemas do Material (TV e celular) saem daqui. */
data class AppPalette(
    val background: Color,
    val backgroundGlow: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceHigh: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val text: Color,
    val textSecondary: Color,
    val border: Color,
    val borderVariant: Color,
    /** Cor do traço da marca "TV" (a mesma marca em todas as aparências). */
    val mark: Color
)

object AppPalettes {
    /** Identidade "TV" amarelo e índigo (#53). */
    val New = AppPalette(
        background = Color(0xFF130E26), backgroundGlow = Color(0xFF2A2050),
        surface = Color(0xFF1C1634), surfaceVariant = Color(0xFF292146), surfaceHigh = Color(0xFF221A3E),
        primary = Color(0xFFFFC42E), onPrimary = Color(0xFF1D1638), primaryContainer = Color(0xFF4A3D82),
        secondary = Color(0xFFB9A8FF), onSecondary = Color(0xFF1D1638), secondaryContainer = Color(0xFF3A3062),
        text = Color(0xFFF2F4F8), textSecondary = Color(0xFFA9A3C2),
        border = Color(0x33FFFFFF), borderVariant = Color(0x22FFFFFF), mark = Color(0xFFFFC42E)
    )

    /** Azul-marinho e turquesa de antes da 4.0.8 (#30). */
    val Classic = AppPalette(
        background = Color(0xFF0B121C), backgroundGlow = Color(0xFF16263A),
        surface = Color(0xFF141A22), surfaceVariant = Color(0xFF1C2430), surfaceHigh = Color(0xFF18202B),
        primary = Color(0xFF00B7FF), onPrimary = Color(0xFF001620), primaryContainer = Color(0xFF003E5C),
        secondary = Color(0xFFFFB800), onSecondary = Color(0xFF1A1300), secondaryContainer = Color(0xFF2A3442),
        text = Color(0xFFF2F4F8), textSecondary = Color(0xFF9AA4B2),
        border = Color(0x33FFFFFF), borderVariant = Color(0x22FFFFFF), mark = Color(0xFF00B7FF)
    )

    /** Preto, branco e amarelo forte: leitura de longe e baixa visão. */
    val HighContrast = AppPalette(
        background = Color(0xFF000000), backgroundGlow = Color(0xFF000000),
        surface = Color(0xFF0E0E0E), surfaceVariant = Color(0xFF1E1E1E), surfaceHigh = Color(0xFF161616),
        primary = Color(0xFFFFE000), onPrimary = Color(0xFF000000), primaryContainer = Color(0xFF3D3D3D),
        secondary = Color(0xFF66CCFF), onSecondary = Color(0xFF000000), secondaryContainer = Color(0xFF2E2E2E),
        text = Color(0xFFFFFFFF), textSecondary = Color(0xFFE6E6E6),
        border = Color(0x99FFFFFF), borderVariant = Color(0x66FFFFFF), mark = Color(0xFFFFE000)
    )

    /** Cinza escuro sem cor de marca: discreto. */
    val Neutral = AppPalette(
        background = Color(0xFF121212), backgroundGlow = Color(0xFF242424),
        surface = Color(0xFF1C1C1C), surfaceVariant = Color(0xFF2A2A2A), surfaceHigh = Color(0xFF232323),
        primary = Color(0xFFCFD8DC), onPrimary = Color(0xFF15191B), primaryContainer = Color(0xFF3A4246),
        secondary = Color(0xFF90A4AE), onSecondary = Color(0xFF15191B), secondaryContainer = Color(0xFF333A3E),
        text = Color(0xFFF0F0F0), textSecondary = Color(0xFFA6A6A6),
        border = Color(0x33FFFFFF), borderVariant = Color(0x22FFFFFF), mark = Color(0xFFE0E0E0)
    )

    fun of(id: AppThemeId): AppPalette = when (id) {
        AppThemeId.NEW -> New
        AppThemeId.CLASSIC -> Classic
        AppThemeId.HIGH_CONTRAST -> HighContrast
        AppThemeId.NEUTRAL -> Neutral
    }
}

/**
 * Aparência escolhida. Guardada em SharedPreferences (leitura sem suspender)
 * para valer já no primeiro quadro da abertura, sem piscar a outra paleta.
 */
object ThemeStore {
    private const val PREFS = "tartatv_theme"
    private const val KEY = "theme"

    private val _theme = MutableStateFlow(AppThemeId.NEW)
    val theme: StateFlow<AppThemeId> = _theme.asStateFlow()

    fun init(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        _theme.value = runCatching { AppThemeId.valueOf(saved ?: "") }.getOrDefault(AppThemeId.NEW)
    }

    fun set(context: Context, id: AppThemeId) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, id.name).apply()
        _theme.value = id
    }

    /**
     * Aparência em uso: as do Premium só valem com o benefício; sem ele (chave
     * vencida ou removida) volta para a Nova, sem perder a escolha guardada.
     */
    fun effective(chosen: AppThemeId, hasPremium: Boolean): AppThemeId =
        if (chosen.premium && !hasPremium) AppThemeId.NEW else chosen
}

/** Aparência e paleta em uso (marca, splash e cores fora do Material). */
val LocalAppTheme = staticCompositionLocalOf { AppThemeId.NEW }
val LocalAppPalette = staticCompositionLocalOf { AppPalettes.New }
