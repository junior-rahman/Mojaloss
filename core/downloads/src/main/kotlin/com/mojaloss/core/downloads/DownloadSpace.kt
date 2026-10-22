package com.mojaloss.core.downloads

import android.content.Context
import android.os.SystemClock
import android.os.storage.StorageManager
import java.io.File

/**
 * Space the system can allocate to us, including cache it can clear (StorageManager, API 26+),
 * rather than File.usableSpace. Cached briefly because transfer reads check it often.
 */
internal class DownloadSpace(context: Context, private val directory: File, private val ttlMs: Long = 2_000) {
    private val storage = context.applicationContext.getSystemService(StorageManager::class.java)
    @Volatile private var cached: Long = -1
    @Volatile private var at: Long = 0

    fun allocatableBytes(): Long {
        val now = SystemClock.elapsedRealtime()
        if (cached >= 0 && now - at < ttlMs) return cached
        val target = directory.takeIf { it.exists() } ?: directory.parentFile ?: directory
        val value = runCatching { storage!!.getAllocatableBytes(storage.getUuidForPath(target)) }
            .getOrElse { target.usableSpace }
        cached = value; at = now
        return value
    }

    fun invalidate() { cached = -1 }
}
