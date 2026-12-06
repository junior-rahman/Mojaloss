package com.mojaloss.core.player

import android.os.SystemClock
import android.util.Log
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/** Discover common decoder capabilities before Play, without creating or preparing a player. */
@UnstableApi
object PlayerDecoderWarmup {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val warmup = OnceDecoderInfoWarmup(
        executor = Executor { work -> scope.launch { work.run() } },
        warmDecoderInfo = {
            MediaCodecUtil.warmDecoderInfoCache(MimeTypes.VIDEO_H264, false, false)
        },
        elapsedRealtimeMs = SystemClock::elapsedRealtime,
        onEvent = { event ->
            // No account, URI, media, codec name or exception message belongs in this log.
            Log.i("PlayerDecoderWarmup", "mime=video/avc; outcome=${event.outcome}; " +
                "elapsed=${event.atMs}; durationMs=${event.durationMs}; " +
                "errorClass=${event.errorClass ?: "none"}")
        },
    )

    /** A visible shell may call this repeatedly; callers never wait for capability discovery. */
    fun start() = warmup.start()
}

internal data class DecoderWarmupEvent(
    val outcome: String,
    val atMs: Long,
    val durationMs: Long = 0,
    val errorClass: String? = null,
)

/** Owns one attempt per process; a warmup failure never changes normal playback admission. */
internal class OnceDecoderInfoWarmup(
    private val executor: Executor,
    private val warmDecoderInfo: () -> Unit,
    private val elapsedRealtimeMs: () -> Long,
    private val onEvent: (DecoderWarmupEvent) -> Unit,
) {
    private val started = AtomicBoolean(false)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        try {
            executor.execute {
                val startedAt = elapsedRealtimeMs()
                emit(DecoderWarmupEvent("started", startedAt))
                try {
                    warmDecoderInfo()
                    val finishedAt = elapsedRealtimeMs()
                    // Media3 logs DecoderQueryException internally. A normal return is not
                    // proof of a supported decoder, successful preparation or rendered media.
                    emit(DecoderWarmupEvent("returned", finishedAt, finishedAt - startedAt))
                } catch (failure: Exception) {
                    val failedAt = elapsedRealtimeMs()
                    emit(DecoderWarmupEvent("error", failedAt, failedAt - startedAt,
                        failure.javaClass.simpleName.take(96)))
                }
            }
        } catch (failure: RuntimeException) {
            emit(DecoderWarmupEvent("dispatch-error", elapsedRealtimeMs(),
                errorClass = failure.javaClass.simpleName.take(96)))
        }
    }

    private fun emit(event: DecoderWarmupEvent) {
        try { onEvent(event) }
        catch (_: RuntimeException) { /* Optional diagnostics cannot block capability discovery. */ }
    }
}
