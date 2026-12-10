@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.mojaloss.core.player

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/**
 * One app-wide player is exposed to the system through [MojaLossPlaybackService].
 * The controller attaches its ExoPlayer; the service publishes it as a MediaSession
 * (notification, lock screen and Bluetooth/headset controls).
 */
object PlaybackSessionRegistry {
    @Volatile var player: Player? = null
        private set
    private val listeners = mutableSetOf<(Player?) -> Unit>()
    private var binding: ListenableFuture<MediaController>? = null

    @Synchronized fun attach(context: Context, value: Player) {
        if (player === value) return
        player = value
        listeners.toList().forEach { it(value) }
        if (binding == null) binding = runCatching {
            // Connecting a controller binds the service; it promotes itself to foreground while playing.
            MediaController.Builder(context.applicationContext,
                SessionToken(context.applicationContext, ComponentName(context.applicationContext, MojaLossPlaybackService::class.java))
            ).buildAsync()
        }.getOrNull()
    }

    @Synchronized fun detach(value: Player) {
        if (player !== value) return
        player = null
        listeners.toList().forEach { it(null) }
        binding?.let { future -> runCatching { MediaController.releaseFuture(future) } }
        binding = null
    }

    @Synchronized internal fun observe(listener: (Player?) -> Unit) { listeners += listener }
    @Synchronized internal fun forget(listener: (Player?) -> Unit) { listeners -= listener }
}
