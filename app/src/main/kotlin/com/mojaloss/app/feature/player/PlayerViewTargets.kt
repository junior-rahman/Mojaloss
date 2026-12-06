package com.mojaloss.app.feature.player

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import java.lang.ref.WeakReference
import java.util.WeakHashMap

/**
 * Move only the output surface between AndroidView hosts. The player, media item,
 * decoder, clock, track selection and speed remain owned by the retained session.
 * All calls happen on the application's main thread, as required by Media3.
 */
@UnstableApi
internal object PlayerViewTargets {
    private val targets = WeakHashMap<Player, WeakReference<PlayerView>>()

    fun attach(player: Player, view: PlayerView) {
        val old = targets[player]?.get()
        if (old === view && view.player === player) return
        // Media3 attaches the replacement before clearing the old surface, avoiding
        // the unnecessary decoder reset caused by old.player=null followed by attach.
        PlayerView.switchTargetView(player, old, view)
        targets[player] = WeakReference(view)
    }

    fun detach(player: Player, view: PlayerView) {
        if (targets[player]?.get() === view) targets.remove(player)
        // A late disposal of the old AndroidView must not detach the new target.
        if (view.player === player) view.player = null
    }
}
