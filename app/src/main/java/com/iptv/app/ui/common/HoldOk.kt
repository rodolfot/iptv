package com.iptv.app.ui.common

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Segurar OK no controle remoto: o controle repete o KeyDown enquanto o botão
 * está apertado (e marca o long press). Dispara [onHold] uma vez e engole o
 * KeyUp, para o clique normal não rodar junto. Ponha antes do `clickable`.
 */
fun Modifier.onHoldOk(onHold: () -> Unit): Modifier = composed {
    var held by remember { mutableStateOf(false) }
    onPreviewKeyEvent { e ->
        val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
        if (!ok) return@onPreviewKeyEvent false
        when (e.type) {
            KeyEventType.KeyDown -> {
                val n = e.nativeKeyEvent
                if (!held && (n.isLongPress || n.repeatCount > 0)) {
                    held = true
                    onHold()
                }
                held
            }
            KeyEventType.KeyUp -> if (held) { held = false; true } else false
            else -> false
        }
    }
}
