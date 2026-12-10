package com.mojaloss.app.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Connections are memory fixtures: no socket or public service is contacted. */
class AppUpdateHttpTest {
    private val metadata = "https://api.github.com/repos/junior-rahman/Mojaloss/releases/latest"
    private val asset = "https://github.com/junior-rahman/Mojaloss/releases/download/v0.1.11/MojaLoss-Sage-0.1.11-debug.apk"
    private val cdn = "https://release-assets.githubusercontent.com/github-production-release-asset/1421546274/fixture?signature=private"

    @Test fun followsPinnedRepositoryRenameAndIdMetadataRoutes() = runBlocking {
        val fixture = Fixture()
        val first = fixture.add(metadata, 301, "/repositories/1421546274/releases/latest")
        val second = fixture.add("https://api.github.com/repositories/1421546274/releases/latest", 200)
        assertTrue(fixture.http.open(metadata, false, release = fixture::release) === second)
        assertTrue(first.closed)
        assertFalse(second.closed)
        assertEquals(listOf(first), fixture.released)
        assertEquals(2, fixture.opened.size)
    }

    @Test fun followsExactAssetAcrossKnownOwnerRenameAndApprovedContentHosts() = runBlocking {
        val fixture = Fixture()
        val renamed = asset.replace("junior-rahman", "JuelHossain")
        fixture.add(asset, 302, renamed)
        fixture.add(renamed, 307, cdn)
        val end = fixture.add(cdn, 200)
        assertTrue(fixture.http.open(asset, true, release = fixture::release) === end)
        assertEquals(3, fixture.opened.size)
        assertEquals(2, fixture.released.size)
    }

    @Test fun metadataCannotEscapeToOtherRepositoryApiRouteOrCdn() = runBlocking {
        listOf(cdn, "https://api.github.com/repos/other/Mojaloss/releases/latest",
            "https://api.github.com/repositories/123/releases/latest",
            "https://api.github.com/repos/junior-rahman/Mojaloss/issues").forEach { target ->
            val fixture = Fixture()
            val first = fixture.add(metadata, 302, target)
            rejected { fixture.http.open(metadata, false, release = fixture::release) }
            assertEquals(listOf(metadata), fixture.opened)
            assertTrue(first.closed)
        }
    }

    @Test fun untrustedDowngradedCredentialAndPortRedirectsAreRejectedBeforeOpening() = runBlocking {
        listOf("http://github.com/junior-rahman/Mojaloss/releases/download/v0.1.11/app.apk",
            "https://user:private@github.com/junior-rahman/Mojaloss/releases/download/v0.1.11/app.apk",
            "https://github.com:8443/junior-rahman/Mojaloss/releases/download/v0.1.11/app.apk",
            "https://release-assets.githubusercontent.com.evil.example/private",
            "https://evil.example/private", "file:///private", "//$INVALID_HOST/private").forEach { target ->
            val fixture = Fixture()
            fixture.add(asset, 302, target)
            val failure = rejected { fixture.http.open(asset, true, release = fixture::release) }
            assertFalse(failure.message.orEmpty().contains("private"))
            assertEquals(listOf(asset), fixture.opened)
            assertEquals(1, fixture.released.size)
        }
    }

    @Test fun transferCannotChangeRepositoryTagAssetOrCdnNamespace() = runBlocking {
        listOf(asset.replace("/Mojaloss/", "/Other/"), asset.replace("/v0.1.11/", "/v0.1.10/"),
            asset.replace("debug.apk", "other.apk"), cdn.replace("1421546274", "123"),
            cdn.replace("/github-production-release-asset/", "/other/"),
            asset.replace("/v0.1.11/", "/v0.1.11%2F/"), asset + "#fragment").forEach { target ->
            val fixture = Fixture()
            fixture.add(asset, 302, target)
            rejected { fixture.http.open(asset, true) }
            assertEquals(listOf(asset), fixture.opened)
        }
    }

    @Test fun invalidInitialUrlNeverCreatesAConnection() = runBlocking {
        val fixture = Fixture()
        rejected { fixture.http.open("https://evil.example/update.apk", true) }
        rejected { fixture.http.open(cdn, true) }
        rejected { fixture.http.open(metadata + "?token=private", false) }
        assertTrue(fixture.opened.isEmpty())
    }

    @Test fun supportsExplicitHttpsPortAndRelativeAssetRedirects() = runBlocking {
        val fixture = Fixture()
        val start = asset.replace("github.com", "GITHUB.COM:443")
        fixture.add(start, 302, "/JuelHossain/Mojaloss/releases/download/v0.1.11/MojaLoss-Sage-0.1.11-debug.apk")
        val end = fixture.add("https://GITHUB.COM:443/JuelHossain/Mojaloss/releases/download/v0.1.11/MojaLoss-Sage-0.1.11-debug.apk", 200)
        assertTrue(fixture.http.open(start, true) === end)
    }

    @Test fun missingMalformedAndRepeatedRedirectsAreSanitizedAndClosed() = runBlocking {
        listOf<String?>(null, " ", "https://[private", asset.replace("github.com", "GITHUB.COM:443")).forEach { target ->
            val fixture = Fixture()
            val first = fixture.add(asset, 302, target)
            val failure = rejected { fixture.http.open(asset, true, release = fixture::release) }
            assertFalse(failure.message.orEmpty().contains("private"))
            assertTrue(first.closed)
            assertEquals(1, fixture.opened.size)
            assertEquals(1, fixture.released.size)
        }
    }

    @Test fun redirectChainStopsAfterFourHopsWithoutOpeningSixth() = runBlocking {
        val fixture = Fixture()
        fixture.add(asset, 302, cdn + "&hop=0")
        repeat(4) { fixture.add(cdn + "&hop=$it", 302, cdn + "&hop=${it + 1}") }
        rejected { fixture.http.open(asset, true, release = fixture::release) }
        assertEquals(5, fixture.opened.size)
        assertEquals(5, fixture.released.size)
        assertTrue(fixture.connections.values.all { it.closed })
    }

    @Test fun absentLatestMetadataIsNeutralButMissingAssetsAreErrors() = runBlocking {
        val fixture = Fixture()
        fixture.add(metadata, 404)
        assertTrue(rejected { fixture.http.open(metadata, false, release = fixture::release) } is NoPublishedUpdate)
        listOf(asset, asset.substringBeforeLast('/') + "/update.json").forEach { target ->
            fixture.add(target, 404)
            val failure = rejected { fixture.http.open(target, true, release = fixture::release) }
            assertTrue(failure is UpdateHttpFailure)
            assertFalse(failure is NoPublishedUpdate)
        }
        assertEquals(3, fixture.released.size)
    }

    @Test fun rateLimitsAndNetworkFailuresRemainErrorsAndReleaseSockets() = runBlocking {
        listOf(403, 429, 500).forEach { code ->
            val fixture = Fixture()
            val response = fixture.add(metadata, code)
            val failure = rejected { fixture.http.open(metadata, false, release = fixture::release) }
            assertTrue(failure is UpdateHttpFailure)
            assertFalse(failure is NoPublishedUpdate)
            assertTrue(response.closed)
        }
        val fixture = Fixture()
        val response = fixture.add(metadata, 200).apply { networkFailure = IOException("fixture network failure") }
        assertTrue(rejected { fixture.http.open(metadata, false, release = fixture::release) } is IOException)
        assertTrue(response.closed)
        assertEquals(listOf(response), fixture.released)
    }

    @Test fun eachHopGetsFreshSafeHeadersAndDoesNotCopySensitiveResponseHeaders() = runBlocking {
        val fixture = Fixture()
        fixture.add(asset, 302, cdn).apply { headers["Set-Cookie"] = "private"; headers["Authorization"] = "private" }
        fixture.add(cdn, 200)
        fixture.http.open(asset, true)
        fixture.connections.values.forEach {
            assertFalse(it.instanceFollowRedirects)
            assertFalse(it.useCaches)
            assertEquals("identity", it.getRequestProperty("Accept-Encoding"))
            assertEquals("application/octet-stream", it.getRequestProperty("Accept"))
            assertTrue(it.requestProperties.keys.none { key -> key.equals("Cookie", true) || key.equals("Authorization", true) })
        }
    }

    @Test fun cancellationDuringRegistrationClosesTheConnection() = runBlocking {
        val fixture = Fixture()
        val response = fixture.add(metadata, 200)
        assertTrue(rejected { fixture.http.open(metadata, false, register = { throw CancellationException("fixture") }, release = fixture::release) } is CancellationException)
        assertTrue(response.closed)
        assertEquals(listOf(response), fixture.released)
    }

    private suspend fun rejected(block: suspend () -> Unit): Exception {
        try { block() } catch (failure: Exception) { return failure }
        throw AssertionError("Expected request to be rejected")
    }

    private class Fixture {
        val connections = mutableMapOf<String, FakeConnection>()
        val opened = mutableListOf<String>()
        val released = mutableListOf<HttpURLConnection>()
        val http = AppUpdateHttp(connectionFactory = { url ->
            opened += url.toString()
            connections[url.toString()] ?: throw AssertionError("Unexpected connection to $url")
        })
        fun add(url: String, code: Int, location: String? = null): FakeConnection = FakeConnection(URL(url), code).also {
            if (location != null) it.headers["Location"] = location
            connections[url] = it
        }
        fun release(connection: HttpURLConnection) { released += connection }
    }

    private class FakeConnection(url: URL, private val code: Int) : HttpURLConnection(url) {
        val headers = mutableMapOf<String, String>()
        var closed = false
        var networkFailure: IOException? = null
        override fun connect() = Unit
        override fun disconnect() { closed = true }
        override fun usingProxy() = false
        override fun getResponseCode(): Int { networkFailure?.let { throw it }; return code }
        override fun getHeaderField(name: String): String? = headers[name]
    }

    private companion object { const val INVALID_HOST = "evil.example" }
}
