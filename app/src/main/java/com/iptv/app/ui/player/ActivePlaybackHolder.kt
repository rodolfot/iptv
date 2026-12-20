@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.iptv.app.ui.player

import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory

/**
 * Activity-scoped holder for the currently active ExoPlayer. Exists so the
 * PlayerScreen can be dismissed (back gesture) without releasing playback,
 * and so a mini-player can keep showing the same instance while the user
 * navigates the rest of the app.
 *
 * The holder owns the ExoPlayer: it's created lazily on first playback and
 * released only when the activity goes away or the user explicitly closes
 * the mini-player. The PlayerScreen and the mini-player both read/write
 * through this holder instead of creating their own players.
 */
class ActivePlaybackHolder {
    var player: ExoPlayer? = null
        private set

    /** Latest PlayerArgs that produced the current playback. Drives the mini-player UI. */
    var args = mutableStateOf<PlayerArgs?>(null)

    /** True when the user backed out of PlayerScreen but kept playback alive. */
    var minimized = mutableStateOf(false)

    /** Tela que controla o player agora (tela cheia ou mini-player). */
    var controls: PlayerControls? = null

    /** Canais do zapping atual — o mini-player troca de canal por aqui. */
    var liveSiblings: List<LiveNav> = emptyList()

    /** "Tocar X" vindo do assistente do sistema pela MediaSession. */
    var onSearchRequest: (String) -> Unit = {}

    private var session: androidx.media3.session.MediaSession? = null

    /** Modo de decoder usado para construir o player atual. Se mudar nas
     *  Configurações, o próximo cold start recria o player com a nova fábrica. */
    var decoderSignature: String? = null
        private set

    fun ensurePlayer(
        context: Context,
        renderersFactory: RenderersFactory? = null,
        signature: String? = null
    ): ExoPlayer {
        val existing = player
        if (existing != null) return existing
        val created = newStreamingPlayer(context, renderersFactory).apply { playWhenReady = true }
        screenAwake = ScreenAwakeLock(context).also(created::addListener)
        created.addListener(PlaybackDiagListener)
        player = created
        decoderSignature = signature
        session = buildPlayerSession(context, created, { controls }, { onSearchRequest(it) })
        return created
    }

    private var screenAwake: ScreenAwakeLock? = null

    fun release() {
        screenAwake?.release()
        screenAwake = null
        AudioOutputOverride.forcePcm = false
        session?.release()
        session = null
        liveSiblings = emptyList()
        player?.release()
        player = null
        decoderSignature = null
        args.value = null
        minimized.value = false
    }
}

/**
 * Mantém a tela ligada enquanto o vídeo toca — em tela cheia, no miniplayer
 * e no PiP. FLAG_KEEP_SCREEN_ON na janela não basta: em TVs TCL/Google TV a
 * janela do app fica "encoberta" por uma camada do sistema (mHoldScreenWindow
 * nulo) e, no PiP, a Activity está pausada — a TV contava como inatividade e
 * abria o aviso de desligamento. O wake lock de tela vale enquanto
 * isPlaying for true e é solto na pausa, no fim ou ao liberar o player.
 */
@Suppress("DEPRECATION") // SCREEN_BRIGHT_WAKE_LOCK: único jeito sem janela em foco
private class ScreenAwakeLock(context: Context) : Player.Listener {
    private val lock = (context.applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager)
        .newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE,
            "tartatv:playback-screen"
        )
        .apply { setReferenceCounted(false) }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        // Timeout de segurança: um vazamento nunca deixa a TV acesa para sempre.
        if (isPlaying) lock.acquire(MAX_HOLD_MS) else release()
    }

    fun release() {
        if (lock.isHeld) lock.release()
    }

    private companion object {
        const val MAX_HOLD_MS = 6 * 60 * 60 * 1000L
    }
}

/**
 * Registra no diário de diagnóstico por que o player pausou ou parou — foco
 * de áudio tomado por outro app (câmera de ré, GPS, chamada), saída de áudio
 * desconectada, fim da mídia, erro — para o "Enviar log" (#diag).
 */
private object PlaybackDiagListener : Player.Listener {
    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        val why = when (reason) {
            Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> "app/usuário"
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> "perdeu foco de áudio"
            Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> "saída de áudio desconectada"
            Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE -> "remoto"
            Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM -> "fim da mídia"
            else -> "motivo $reason"
        }
        com.iptv.app.diag.DiagLog.i("Player playWhenReady=$playWhenReady ($why)")
    }

    override fun onPlaybackSuppressionReasonChanged(reason: Int) {
        val why = when (reason) {
            Player.PLAYBACK_SUPPRESSION_REASON_NONE -> "nenhuma"
            Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS -> "foco de áudio perdido temporariamente"
            else -> "motivo $reason"
        }
        com.iptv.app.diag.DiagLog.i("Player supressão: $why")
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        val name = when (playbackState) {
            Player.STATE_IDLE -> "IDLE"
            Player.STATE_BUFFERING -> "BUFFERING"
            Player.STATE_READY -> "READY"
            Player.STATE_ENDED -> "ENDED"
            else -> "$playbackState"
        }
        com.iptv.app.diag.DiagLog.i("Player estado=$name")
    }

    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
        com.iptv.app.diag.DiagLog.e("Player erro ${error.errorCodeName}", error)
    }
}

val LocalPlaybackHolder = compositionLocalOf<ActivePlaybackHolder?> { null }
