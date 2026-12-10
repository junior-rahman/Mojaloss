package com.mojaloss.core.downloads

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import android.os.Looper
import androidx.media3.datasource.DataSpec
import com.mojaloss.core.model.*
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okio.buffer
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowNetworkInfo
import java.io.File
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/** Real Media3 queue/cache/HTTP adapter. Every HTTP response is intercepted before DNS. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
@LooperMode(LooperMode.Mode.PAUSED)
class DownloadTransferRegressionTest {
    @Test fun downloadCompletesAndTheOriginalBytesAreReadableWithoutNetwork() = exerciseTransfer()

    @Test fun missingMetadataSizeIsLearnedFromTheOriginalResponse() = exerciseTransfer(knownSize = false)

    @Test fun interruptedTransferRetriesTheVerifiedRangeAndProducesTheCompleteOriginal() =
        exerciseTransfer(interrupt = true)

    private fun exerciseTransfer(knownSize: Boolean = true, interrupt: Boolean = false) {
        val base = RuntimeEnvironment.getApplication()
        val root = File(base.noBackupFilesDir, "transfer-${UUID.randomUUID()}").apply { mkdirs() }
        val starts = CopyOnWriteArrayList<Intent>()
        val foregroundStarts = CopyOnWriteArrayList<Intent>()
        val context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = root
            override fun startService(intent: Intent): ComponentName = intent.component!!.also { starts += intent }
            override fun startForegroundService(intent: Intent): ComponentName = startService(intent).also { foregroundStarts += intent }
        }
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        shadowOf(connectivity).setActiveNetworkInfo(ShadowNetworkInfo.newInstance(
            NetworkInfo.DetailedState.CONNECTED, ConnectivityManager.TYPE_WIFI, 0, true, true))
        val capabilities = org.robolectric.shadows.ShadowNetworkCapabilities.newInstance()
        shadowOf(capabilities).addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, capabilities)
        val bytes = javaClass.getResourceAsStream("/offline-player-fixture.mp4")!!.use { it.readBytes() }
        val calls = CopyOnWriteArrayList<okhttp3.Request>()
        val interruptTransfer = java.util.concurrent.atomic.AtomicBoolean(interrupt)
        val client = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .dns(object : okhttp3.Dns {
                override fun lookup(hostname: String): List<java.net.InetAddress> = error("Tests must never resolve a host")
            })
            .addInterceptor { chain ->
                calls += chain.request()
                assertEquals("MediaBrowser Token=\"fixture-only\"", chain.request().header("Authorization"))
                assertEquals(null, chain.request().header("X-Emby-Token"))
                val offset = chain.request().header("Range")?.removePrefix("bytes=")?.substringBefore('-')?.toInt() ?: 0
                if (offset > 0) assertEquals("\"original-v1\"", chain.request().header("If-Range"))
                val responseBytes = bytes.copyOfRange(offset, bytes.size)
                val body = object : okhttp3.ResponseBody() {
                    override fun contentType() = "video/mp4".toMediaType()
                    override fun contentLength() = responseBytes.size.toLong()
                    private val stream = object : okio.ForwardingSource(okio.Buffer().write(responseBytes)) {
                        private var transferred = 0L
                        override fun read(sink: okio.Buffer, byteCount: Long): Long {
                            if (interruptTransfer.get() && (offset > 0 || transferred >= 65_536)) throw java.io.IOException("Fixture connection interrupted")
                            return super.read(sink, byteCount.coerceAtMost(8192)).also { if (it > 0) transferred += it }
                        }
                    }.buffer()
                    override fun source() = stream
                }
                Response.Builder().request(chain.request()).code(if (offset > 0) 206 else 200).message("Fixture")
                    .protocol(Protocol.HTTP_1_1).header("Content-Type", "video/mp4")
                    .header("Content-Length", responseBytes.size.toString()).header("ETag", "\"original-v1\"")
                    .apply { if (offset > 0) header("Content-Range", "bytes $offset-${bytes.lastIndex}/${bytes.size}") }
                    .body(body).build()
            }.build()
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val owner = SessionScope("https://never-contact.example.test/jelly/", "fixture-account", 1)
        val source = DownloadSource(MediaTitle("movie", "Fixture", isPlayable = true),
            "${owner.serverUrl}Items/movie/Download", owner, bytes.size.toLong().takeIf { knownSize }, "video/mp4", "movie")
        val runtime = OfflineDownloads(context, parent,
            { DownloadAuthorization(owner, mapOf("Authorization" to "MediaBrowser Token=\"fixture-only\"")) },
            DownloadRuntimeEnvironment(httpClient = client))
        try {
            runtime.setOwner(owner)
            assertTrue(await(parent) { runtime.enqueue(source) } is OperationResult.Success)
            pumpUntil { runtime.library.value.items.singleOrNull()?.let {
                it.status == DownloadStatus.READY || it.status == DownloadStatus.ERROR
            } == true }
            if (interrupt) {
                val failed = runtime.library.value.items.single()
                assertEquals(DownloadStatus.ERROR, failed.status)
                assertTrue("Interrupted bytes must be preserved", runtime.cachedBytes() > 0)
                interruptTransfer.set(false)
                runtime.retry(failed.id)
                pumpUntil { runtime.library.value.items.singleOrNull()?.status == DownloadStatus.READY }
                assertTrue("Retry must use a byte range", calls.any { it.header("Range") != null })
            }
            val item = runtime.library.value.items.single()
            assertEquals(item.message, DownloadStatus.READY, item.status)
            assertEquals(bytes.size.toLong(), item.bytesDownloaded)
            val requestsBeforeOfflineRead = calls.size
            val local = runtime.cacheOnlyDataSourceFactory().createDataSource()
            val actual = await(parent) { withContext(Dispatchers.IO) {
                local.open(DataSpec.Builder().setUri(source.url).setKey(item.id).build())
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                try { while (true) { val count = local.read(buffer, 0, buffer.size); if (count < 0) break; output.write(buffer, 0, count) } }
                finally { local.close() }
                output.toByteArray()
            } }
            assertArrayEquals(bytes, actual)
            assertEquals(requestsBeforeOfflineRead, calls.size)
            assertTrue("Active downloads must start the foreground service", foregroundStarts.isNotEmpty())
        } finally {
            await(parent) { runtime.release() }; parent.cancel()
            client.dispatcher.executorService.shutdownNow(); client.connectionPool.evictAll()
            root.deleteRecursively()
        }
    }

    private fun <T> await(scope: CoroutineScope, block: suspend () -> T): T {
        val job = scope.async { block() }
        pumpUntil { job.isCompleted }
        return runBlocking { job.await() }
    }
    private fun pumpUntil(condition: () -> Boolean) {
        val end = System.nanoTime() + 20_000_000_000
        while (!condition()) {
            check(System.nanoTime() < end) { "Download operation timed out" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }
}
