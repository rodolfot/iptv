@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.iptv.app.ui.player

import android.content.Context
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * O que a tela que hospeda o player (tela cheia ou mini-player) sabe fazer e o
 * ExoPlayer sozinho não: trocar de canal, abrir outro conteúdo, fechar.
 * Devolver false = "não tratei".
 */
interface PlayerControls {
    /** +1 próximo, -1 anterior. */
    fun skip(delta: Int): Boolean
    fun open(args: PlayerArgs): Boolean = false
    fun openTracks(): Boolean = false
    fun close(): Boolean = false
}

/**
 * MediaSession do player (#23, #52). É por ela que chegam os comandos que não
 * passam pela janela do app: botões ⏭/⏮/⏯ do volante, Bluetooth, fones e o
 * assistente do sistema. Vive junto do player (não da tela), então continua
 * valendo no mini-player, no PiP e na volta do standby.
 *
 * No Ao Vivo, ⏭/⏮ trocam de canal — o Media3 sozinho tentaria pular para o
 * próximo item da playlist, que num canal ao vivo não existe.
 */
internal fun buildPlayerSession(
    context: Context,
    player: Player,
    controls: () -> PlayerControls?,
    onSearch: (String) -> Unit
): MediaSession? {
    val forwarding = object : ForwardingPlayer(player) {
        override fun getAvailableCommands(): Player.Commands =
            super.getAvailableCommands().buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .build()

        override fun isCommandAvailable(command: Int): Boolean =
            command == Player.COMMAND_SEEK_TO_NEXT ||
                command == Player.COMMAND_SEEK_TO_PREVIOUS ||
                super.isCommandAvailable(command)

        override fun seekToNext() {
            if (controls()?.skip(1) != true) super.seekToNext()
        }

        override fun seekToPrevious() {
            if (controls()?.skip(-1) != true) super.seekToPrevious()
        }

        override fun seekToNextMediaItem() {
            if (controls()?.skip(1) != true) super.seekToNextMediaItem()
        }

        override fun seekToPreviousMediaItem() {
            if (controls()?.skip(-1) != true) super.seekToPreviousMediaItem()
        }
    }
    val callback = object : MediaSession.Callback {
        /**
         * "Tocar X" do assistente (onPlayFromSearch) chega como um item com
         * searchQuery. Quem resolve é o app (catálogo, PIN, Premium); a falha
         * devolvida só impede o Media3 de mexer na playlist atual.
         */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            mediaItems
                .firstNotNullOfOrNull { it.requestMetadata.searchQuery?.takeIf(String::isNotBlank) }
                ?.let(onSearch)
            return Futures.immediateFailedFuture(UnsupportedOperationException())
        }
    }
    return runCatching {
        MediaSession.Builder(context, forwarding)
            .setId("tartatv-player-${System.identityHashCode(player)}")
            .setCallback(callback)
            .build()
    }.getOrNull()
}
