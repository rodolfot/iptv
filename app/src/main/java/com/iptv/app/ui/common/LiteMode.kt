package com.iptv.app.ui.common

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.basicMarquee
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Modo leve: automático (aparelho fraco), sempre ligado ou sempre desligado. */
enum class LiteSetting { AUTO, ON, OFF }

/**
 * Modo leve para aparelhos fracos (#54): TV box e centrais multimídia com
 * pouca memória. Liga sozinho com até ~2 GB de RAM (ou aparelho marcado pelo
 * Android como de pouca memória) e pode ser forçado em Configurações.
 *
 * Com ele: imagens em 16 bits e cache menor, menos vídeo guardado no player,
 * sem prévia de canal (OK abre direto em tela cheia) e sem letreiro rolando
 * no item em foco. Lido sem suspender (SharedPreferences) porque o carregador
 * de imagens e o player o consultam fora da tela.
 */
object LiteMode {
    private const val PREFS = "tartatv_perf"
    private const val KEY = "lite_mode"
    /** Abaixo disto conta como aparelho fraco (aparelhos de 2 GB informam ~1,8–2 GB). */
    private const val LOW_RAM_BYTES = 2_500L * 1024 * 1024

    private val _setting = MutableStateFlow(LiteSetting.AUTO)
    val setting: StateFlow<LiteSetting> = _setting.asStateFlow()

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    @Volatile
    var lowEndDevice: Boolean = false
        private set

    fun init(context: Context) {
        lowEndDevice = detectLowEnd(context)
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        _setting.value = runCatching { LiteSetting.valueOf(saved ?: "") }.getOrDefault(LiteSetting.AUTO)
        _enabled.value = resolve(_setting.value, lowEndDevice)
    }

    fun set(context: Context, value: LiteSetting) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, value.name).apply()
        _setting.value = value
        _enabled.value = resolve(value, lowEndDevice)
    }

    /** Ligado agora (para quem não é Compose: player, imagens). */
    fun active(): Boolean = _enabled.value

    fun resolve(setting: LiteSetting, lowEnd: Boolean): Boolean = when (setting) {
        LiteSetting.ON -> true
        LiteSetting.OFF -> false
        LiteSetting.AUTO -> lowEnd
    }

    private fun detectLowEnd(context: Context): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        if (am.isLowRamDevice) return true
        val info = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        return info.totalMem in 1 until LOW_RAM_BYTES
    }
}

@Composable
fun rememberLiteMode(): Boolean {
    val on by LiteMode.enabled.collectAsState()
    return on
}

/** Letreiro rolando no texto em foco, menos no modo leve (animação contínua por item). */
@Composable
fun Modifier.focusMarquee(focused: Boolean): Modifier =
    if (focused && !rememberLiteMode()) this.basicMarquee(iterations = Int.MAX_VALUE) else this
