package com.iptv.app.voice

import android.app.SearchManager
import android.content.Intent
import android.provider.MediaStore
import com.iptv.app.ui.player.PlayerArgs

/** Pedido que chega de fora da interface: deep link, busca do sistema ou Assistente. */
sealed interface ExternalRequest {
    data class Play(val args: PlayerArgs) : ExternalRequest
    data class Channel(val text: String) : ExternalRequest
    data class Category(val text: String) : ExternalRequest
    data class Search(val text: String) : ExternalRequest

    /** Texto falado — passa pelo interpretador e exige Premium. */
    data class Voice(val text: String) : ExternalRequest

    companion object {
        /** Simula a fala sem microfone (adb). Sem intent-filter: um site não alcança. */
        const val ACTION_VOICE_COMMAND = "com.iptv.app.action.VOICE_COMMAND"
        const val EXTRA_TEXT = "texto"
        private const val ACTION_GOOGLE_SEARCH = "com.google.android.gms.actions.SEARCH_ACTION"

        fun from(intent: Intent?): ExternalRequest? {
            intent ?: return null
            fun query(key: String = SearchManager.QUERY) =
                intent.getStringExtra(key)?.trim()?.takeIf { it.isNotEmpty() }
            return when (intent.action) {
                ACTION_VOICE_COMMAND -> query(EXTRA_TEXT)?.let(::Voice)
                MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH -> query()?.let(::Voice)
                Intent.ACTION_SEARCH, ACTION_GOOGLE_SEARCH -> query()?.let(::Search)
                else -> {
                    val uri = intent.data?.takeIf { it.scheme == "tartatv" } ?: return null
                    val target = uri.pathSegments.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                    when (uri.authority) {
                        "canal" -> target?.let(::Channel)
                        "categoria" -> target?.let(::Category)
                        else -> PlayerArgs.fromDeepLink(uri)?.let(::Play)
                    }
                }
            }
        }
    }
}
