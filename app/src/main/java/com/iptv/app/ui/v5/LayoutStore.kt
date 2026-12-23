package com.iptv.app.ui.v5

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Modelo de telas (5.0): o Novo (Início com destaque, detalhe em tela cheia,
 * mini-guia no Ao Vivo, busca única, perfis na abertura e modo carro) ou o
 * Legado (as telas de antes da 5.0, intocadas). Independe da aparência de
 * cores ([com.iptv.app.ui.theme.AppThemeId]): as duas combinam com qualquer uma.
 *
 * Guardado em SharedPreferences (leitura sem suspender) para valer já no
 * primeiro quadro.
 */
enum class AppLayout { NEW, LEGACY }

object LayoutStore {
    private const val PREFS = "tartatv_layout"
    private const val KEY = "layout"
    private const val KEY_NOTICE = "notice_v5_shown"

    private val _layout = MutableStateFlow(AppLayout.NEW)
    val layout: StateFlow<AppLayout> = _layout.asStateFlow()

    private val _noticePending = MutableStateFlow(false)
    /** Aviso "conheça o novo visual / dá para voltar ao Legado", uma vez só. */
    val noticePending: StateFlow<Boolean> = _noticePending.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _layout.value = runCatching { AppLayout.valueOf(p.getString(KEY, null) ?: "") }.getOrDefault(AppLayout.NEW)
        _noticePending.value = !p.getBoolean(KEY_NOTICE, false)
    }

    fun set(context: Context, layout: AppLayout) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, layout.name).apply()
        _layout.value = layout
    }

    fun dismissNotice(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_NOTICE, true).apply()
        _noticePending.value = false
    }
}

/** Modelo de telas em uso. */
val LocalAppLayout = staticCompositionLocalOf { AppLayout.NEW }
