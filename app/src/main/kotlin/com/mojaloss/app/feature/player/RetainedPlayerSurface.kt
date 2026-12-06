package com.mojaloss.app.feature.player

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import java.util.WeakHashMap

/**
 * One native output view per retained playback session. Compose presentations own
 * independent FrameLayout hosts; only this view moves between them. No composition
 * slots, player preparation, media item or track parameters move with the host.
 */
@UnstableApi
class RetainedPlayerSurface(context: Context, private val player: Player) : AutoCloseable {
    val view: PlayerView
    // Device overrides have the same lifetime as this session, not its replaceable
    // inline/fullscreen Compose presentations.
    internal val deviceLevels: PlayerDeviceLevels
    private val screenOnBinding: PlayerScreenOnBinding
    private val retiredHosts = WeakHashMap<FrameLayout, Boolean>()
    private var host: FrameLayout? = null
    private var closed = false

    init {
        checkMainThread()
        deviceLevels = PlayerDeviceLevels(context, context.playerActivity())
        view = PlayerView(context).apply {
            useController = false
            setKeepContentOnPlayerReset(false)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        PlayerViewTargets.attach(player, view)
        screenOnBinding = PlayerScreenOnBinding(view, player)
    }

    fun acquire(host: FrameLayout) {
        checkMainThread()
        if (closed || retiredHosts.containsKey(host)) return
        if (this.host !== host) this.host?.let { retiredHosts[it] = true }
        if (view.parent !== host) {
            (view.parent as? ViewGroup)?.removeView(view)
            host.addView(view, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        this.host = host
    }

    fun release(host: FrameLayout) {
        checkMainThread()
        // An outgoing AndroidView may be released after its replacement acquired
        // the surface. It must never remove the view from the current host.
        if (this.host !== host) return
        retiredHosts[host] = true
        if (view.parent === host) host.removeView(view)
        this.host = null
        // Keep the player attached while another presentation takes ownership.
    }

    override fun close() {
        checkMainThread()
        if (closed) return
        closed = true
        deviceLevels.restoreBrightness()
        screenOnBinding.close()
        PlayerViewTargets.detach(player, view)
        (view.parent as? ViewGroup)?.removeView(view)
        host = null
        retiredHosts.clear()
    }

    private fun checkMainThread() {
        check(Looper.myLooper() == Looper.getMainLooper()) { "Playback surfaces must be used on the main thread" }
    }
}
