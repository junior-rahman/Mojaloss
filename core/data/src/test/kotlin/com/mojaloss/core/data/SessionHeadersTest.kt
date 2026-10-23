package com.mojaloss.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionHeadersTest {
    @Test fun missingTokenGivesNoArtworkHeaders() = assertEquals(emptyMap<String, String>(), SessionHeaders.artwork(null))
    @Test fun blankTokenIsTreatedAsSignedOut() = assertNull(SessionHeaders.playback("  "))
    @Test fun liveTokenIsSentWithModernScheme() =
        assertEquals(mapOf("Authorization" to "MediaBrowser Token=\"t\""), SessionHeaders.playback("t"))
    @Test fun downloadUsesModernSchemeNotLegacyHeader() {
        val headers = SessionHeaders.download("abc123")!!
        assertEquals(setOf("Authorization"), headers.keys)
        assertEquals("MediaBrowser Token=\"abc123\"", headers["Authorization"])
    }
    @Test fun signedOutDownloadHasNoHeaders() = assertNull(SessionHeaders.download(""))
    @Test fun quotesAreEscaped() = assertEquals("MediaBrowser Token=\"a\\\"b\"", SessionHeaders.value("a\"b"))
}
