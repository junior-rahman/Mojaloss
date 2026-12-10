package com.mojaloss.core.model

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Family invite link: mojaloss://join?code=123456&server=https://host/base
 * Carries only the public Quick Connect code and the server address. Never a token or password.
 */
data class JoinLink(val code: String, val serverUrl: String?) {
    fun toUri(): String = "mojaloss://join?code=$code" + (serverUrl?.let { "&server=" + URLEncoder.encode(it, "UTF-8") } ?: "")

    companion object {
        private val CODE = Regex("^[0-9]{6}$")
        fun normalizeCode(raw: String): String? = raw.filter { !it.isWhitespace() && it != '-' }.takeIf { CODE.matches(it) }

        /** Parses a scanned/opened link or a typed code. Rejects anything else, including extra secrets. */
        fun parse(raw: String?): JoinLink? {
            val text = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= 512 } ?: return null
            normalizeCode(text)?.let { return JoinLink(it, null) }
            val uri = runCatching { URI(text) }.getOrNull() ?: return null
            if (!uri.scheme.equals("mojaloss", true) || !uri.host.equals("join", true)) return null
            val params = (uri.rawQuery ?: return null).split('&').mapNotNull { part ->
                val i = part.indexOf('='); if (i <= 0) null else
                    part.substring(0, i).lowercase() to runCatching { URLDecoder.decode(part.substring(i + 1), "UTF-8") }.getOrNull()
            }.toMap()
            if (params.keys.any { it !in setOf("code", "server") }) return null
            val code = normalizeCode(params["code"] ?: return null) ?: return null
            val server = params["server"]?.takeIf { it.isNotBlank() }?.let { s ->
                val u = runCatching { URI(s) }.getOrNull() ?: return null
                if (!u.scheme.equals("https", true) || u.host.isNullOrBlank() || u.userInfo != null || u.rawQuery != null || u.rawFragment != null) return null
                s.trimEnd('/')
            }
            return JoinLink(code, server)
        }
    }
}

/** Pure Quick Connect wait policy for a joining device: poll every [intervalMs] until approved or [expiryMs]. */
object QuickConnectWait {
    const val INTERVAL_MS = 5_000L
    const val EXPIRY_MS = 300_000L
    sealed interface Step { data object Poll : Step; data object Authenticate : Step; data object Expired : Step }
    fun next(startedAtMs: Long, nowMs: Long, authenticated: Boolean): Step = when {
        authenticated -> Step.Authenticate
        nowMs - startedAtMs >= EXPIRY_MS || nowMs < startedAtMs -> Step.Expired
        else -> Step.Poll
    }
}

/** Outcome of approving another device from a signed-in phone. */
sealed interface ApproveResult {
    data object Approved : ApproveResult
    data class Failed(val message: String) : ApproveResult
}
