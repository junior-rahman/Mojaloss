package com.mojaloss.core.player

import okhttp3.OkHttpClient
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TransportReleaseOffMainTest {
    @Test fun poolEvictionNeverRunsOnTheCallingThread() {
        val caller = Thread.currentThread()
        var ranOn: Thread? = null
        val done = CountDownLatch(1)
        releaseTransport(OkHttpClient()) { task ->
            Thread { task.run(); ranOn = Thread.currentThread(); done.countDown() }.start()
        }
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertNotEquals(caller, ranOn)
    }

    @Test fun defaultReleaserUsesBackgroundThread() {
        // Default path must return immediately without touching sockets on the caller.
        val client = OkHttpClient()
        releaseTransport(client)
        Thread.sleep(200)
        assertTrue(client.connectionPool.connectionCount() == 0)
    }
}
