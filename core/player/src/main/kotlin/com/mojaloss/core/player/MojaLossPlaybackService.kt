package com.mojaloss.core.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/**
 * MediaSessionService (foregroundServiceType=mediaPlayback). Media3 posts the media notification
 * and runs in the foreground only while the shared player is playing. Audio focus and
 * becoming-noisy are handled by the ExoPlayer itself (Media3MainPlayerController).
 */
@UnstableApi
class MojaLossPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val onPlayer: (Player?) -> Unit = { value ->
        val current = session
        when {
            value == null -> { current?.release(); session = null; stopSelf() }
            current == null -> session = build(value)
            current.player !== value -> current.player = value
        }
    }

    override fun onCreate() {
        super.onCreate()
        PlaybackSessionRegistry.observe(onPlayer)
        PlaybackSessionRegistry.player?.let { session = build(it) }
    }

    private fun build(player: Player): MediaSession {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val builder = MediaSession.Builder(this, player).setId("mojaloss-playback")
        if (launch != null) builder.setSessionActivity(
            PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        return builder.build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping the app away stops video; nothing should keep playing invisibly.
        session?.player?.let { if (!it.playWhenReady || it.mediaItemCount == 0) stopSelf() else { it.pause(); stopSelf() } }
    }

    override fun onDestroy() {
        PlaybackSessionRegistry.forget(onPlayer)
        session?.release(); session = null
        super.onDestroy()
    }
}
