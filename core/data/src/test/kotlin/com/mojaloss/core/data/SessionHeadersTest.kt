package com.mojaloss.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionHeadersTest {
    @Test fun missingTokenGivesNoArtworkHeaders() = assertEquals(emptyMap<String, String>(), SessionHeaders.artwork(null))
    @Test fun blankTokenIsTreatedAsSignedOut() = assertNull(SessionHeaders.playback("  "))
    @Test fun liveTokenIsSent() = assertEquals(mapOf("X-Emby-Token" to "t"), SessionHeaders.playback("t"))
}
