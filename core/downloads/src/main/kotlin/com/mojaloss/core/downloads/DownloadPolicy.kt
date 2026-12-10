package com.mojaloss.core.downloads

import java.net.URI
import java.security.MessageDigest
import com.mojaloss.core.model.DownloadStorageBudget

/** Pure guards shared by enqueue, each transfer open and the offline playback boundary. */
internal object DownloadPolicy {
    const val QUOTA_BYTES = DownloadStorageBudget.DEFAULT_BYTES
    const val MAX_QUOTA_BYTES = DownloadStorageBudget.MAX_BYTES
    const val DISK_RESERVE_BYTES = 256L * 1024 * 1024
    fun ownerKey(server: String, account: String): String = sha("${server.trimEnd('/')}\n$account")
    fun id(owner: String, item: String, source: String): String = sha("$owner\u0000$item\u0000$source")
    fun fingerprint(url: String, source: String, size: Long?): String = sha("$url\u0000$source\u0000${size ?: -1}")
    fun isSafeOriginal(server: String, source: String, item: String): Boolean = runCatching {
        val base = URI(server)
        val uri = URI(source)
        if (!item.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,255}")) || item == "." || item == ".." ||
            base.host == null || base.rawUserInfo != null || base.rawQuery != null || base.rawFragment != null ||
            base.scheme != "https" || uri.scheme != "https" || uri.rawUserInfo != null ||
            uri.rawFragment != null || !base.host.equals(uri.host, true) || port(base) != port(uri)) return false
        val root = base.path.orEmpty().trimEnd('/')
        val expected = "$root/Items/$item/Download"
        if (uri.path != expected || uri.rawPath.contains("%", true)) return false
        // Only the chosen source identifier is permitted; tokens and redirect/transcode URLs never persist.
        val parameters = uri.rawQuery.orEmpty().split('&').filter(String::isNotEmpty)
        parameters.size <= 1 && parameters.all {
            val pair = it.split('=', limit = 2)
            pair.size == 2 && pair[0].equals("mediaSourceId", true) && pair[1].isNotBlank()
        }
    }.getOrDefault(false)
    fun canWrite(cacheBytes: Long, usableBytes: Long, nextBytes: Long, quota: Long = QUOTA_BYTES): Boolean =
        quota in 0..MAX_QUOTA_BYTES && nextBytes >= 0 && nextBytes <= quota && cacheBytes >= 0 &&
            cacheBytes <= quota - nextBytes && usableBytes >= DISK_RESERVE_BYTES && nextBytes <= usableBytes - DISK_RESERVE_BYTES
    /** Includes every queued known-size original without overflowing a 32- or 64-bit sum. */
    fun canReserve(cacheBytes: Long, usableBytes: Long, remaining: Iterable<Long>, quota: Long): Boolean {
        if (quota !in 0..MAX_QUOTA_BYTES) return false
        var reserved = 0L
        for (bytes in remaining) {
            if (bytes < 0 || bytes > quota - reserved) return false
            reserved += bytes
        }
        return canWrite(cacheBytes, usableBytes, reserved, quota)
    }
    fun isProgressiveContentType(value: String?): Boolean {
        val type = value?.substringBefore(';')?.trim()?.lowercase() ?: return true
        return type.startsWith("video/") || type.startsWith("audio/") || type in setOf(
            "application/octet-stream", "binary/octet-stream", "application/mp4", "application/x-matroska", "application/x-download")
    }
    fun validator(etag: String?, modified: String?): String? =
        etag?.takeIf { it.isNotBlank() && !it.trimStart().startsWith("W/", true) }
            ?: modified?.takeIf(String::isNotBlank)
    fun sameValidator(stored: String?, etag: String?, modified: String?): Boolean =
        stored != null && stored == validator(etag, modified)
    fun rangeTotal(value: String?, position: Long, responseLength: Long?): Long? {
        if (position < 0) return null
        val parts = value?.let { Regex("bytes ([0-9]+)-([0-9]+)/([0-9]+)").matchEntire(it.trim()) } ?: return null
        val start = parts.groupValues[1].toLongOrNull() ?: return null
        val end = parts.groupValues[2].toLongOrNull() ?: return null
        val total = parts.groupValues[3].toLongOrNull() ?: return null
        if (start != position || end < start || total <= end) return null
        if (responseLength != null && responseLength != end - start + 1) return null
        return total
    }
    private fun port(uri: URI) = if (uri.port == -1) 443 else uri.port
    private fun sha(value: String) = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        .joinToString("") { "%02x".format(it) }
}
