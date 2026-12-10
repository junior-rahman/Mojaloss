package com.mojaloss.app

import com.mojaloss.app.feature.player.offlineStatusText
import com.mojaloss.app.feature.ui.platformMonogram
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineStatusTextTest {
    @Test fun offlineIndicatorShowsBufferedTime() {
        assertEquals("Offline — waiting for connection", offlineStatusText(0))
        assertEquals("Offline — playing buffered 42s", offlineStatusText(42_900))
        assertEquals("Offline — playing buffered 3m 5s", offlineStatusText(185_000))
    }
    @Test fun platformMonograms() {
        assertEquals("AT", platformMonogram("Apple TV+")); assertEquals("Ne", platformMonogram("Netflix")); assertEquals("Di", platformMonogram("Disney+"))
    }
}
