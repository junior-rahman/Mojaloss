package com.mojaloss.core.data

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mojaloss.core.model.*
import kotlinx.coroutines.*
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/** Real SDK and encrypted cache; every response is intercepted before DNS. */
@RunWith(AndroidJUnit4::class)
class PlatformDiscoveryDataTest {
    @Test fun discoveryReadsOnlyMetadataAndPreviewStaysBoundToOneExactServerTarget() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            assertTrue(f.requests.none { it.url.encodedPath == "/jelly/Items" })
            val sources = success(f.repository.platformCollections())
            assertEquals(listOf("Netflix Movies", "Netflix Series", "Prime Video"), sources.map { it.name })
            assertEquals(2, recognizedPlatforms(sources).size)
            assertTrue(f.titleRequests().isEmpty())
            val first = success(f.repository.platformTitles(id(101)))
            assertEquals(listOf(id(201)), first.map { it.id })
            val request = f.titleRequests().single()
            assertEquals(id(101), request.url.queryParameter("parentId"))
            assertEquals("12", request.url.queryParameter("limit"))
            assertEquals(listOf("Movie", "Series"), request.url.queryParameterValues("includeItemTypes"))
            assertEquals("false", request.url.queryParameter("collapseBoxSetItems"))
            assertEquals(listOf("PremiereDate", "ProductionYear", "SortName"), request.url.queryParameterValues("sortBy"))
            assertEquals("false", request.url.queryParameter("enableTotalRecordCount"))
            val reads = f.requests.size
            assertEquals(first, success(f.repository.platformTitles(id(101))))
            assertEquals(reads, f.requests.size)
            assertEquals(listOf(id(202)), success(f.repository.platformTitles(id(102))).map { it.id })
            assertEquals(0, f.transport.dnsAttempts.get())
        }
    }

    @Test fun arbitraryUnrecognizedAndMalformedSourceIdsCannotRequestAnyTitles() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            for (source in listOf("bad-id", id(999), id(0))) {
                val result = f.repository.platformTitles(source)
                assertTrue(result is OperationResult.Failure)
                assertEquals(OperationRecovery.RESET_SOURCE, (result as OperationResult.Failure).recovery)
            }
            assertTrue(f.titleRequests().isEmpty())
        }
    }

    @Test fun incompleteBroadDirectoryUsesOnlyBoundedNamedSearchesAndAuthorizedViews() = runBlocking(Dispatchers.IO) {
        Fixture { request -> when {
            request.url.encodedPath == "/jelly/UserViews" -> page(listOf(directory(120, "Hulu", "UserView")))
            metadata(request) && request.url.queryParameter("searchTerm") == null -> page(listOf(directory(103, "Documentaries")), 400)
            metadata(request) && request.url.queryParameter("searchTerm") == "Netflix" -> page(listOf(directory(101, "Netflix Movies")))
            metadata(request) && request.url.queryParameter("searchTerm") == "Prime" -> page(listOf(directory(110, "Prime Video")))
            metadata(request) -> page(emptyList())
            else -> null
        } }.use { f ->
            f.connect()
            val sources = success(f.repository.platformCollections())
            assertEquals(setOf(PlatformBrand.NETFLIX, PlatformBrand.PRIME_VIDEO, PlatformBrand.HULU), recognizedPlatforms(sources).map { it.brand }.toSet())
            val metadata = f.requests.filter(::metadata)
            assertEquals(1 + PLATFORM_METADATA_TERMS.size, metadata.size)
            assertTrue(metadata.all { it.url.queryParameter("startIndex") == "0" })
            assertTrue(metadata.filter { it.url.queryParameter("searchTerm") != null }.all { it.url.queryParameter("limit") == "20" })
            assertTrue(f.titleRequests().isEmpty())
            val views = f.requests.single { it.url.encodedPath == "/jelly/UserViews" }
            assertEquals("false", views.url.queryParameter("includeHidden"))
            assertEquals("false", views.url.queryParameter("includeExternalContent"))
        }
    }

    @Test fun badPreviewCannotReplaceAcceptedCacheAndForceBypassesBothCaches() = runBlocking(Dispatchers.IO) {
        val invalid = AtomicBoolean(false)
        Fixture { request ->
            if (!metadata(request) && request.url.encodedPath == "/jelly/Items" && invalid.get())
                page(listOf(directory(999, "Wrong container"))) else null
        }.use { f ->
            f.connect()
            val original = success(f.repository.platformTitles(id(101)))
            invalid.set(true)
            assertTrue(f.repository.platformTitles(id(101), force = true) is OperationResult.Failure)
            assertEquals(original, success(f.repository.platformTitles(id(101))))
            assertEquals("home_platform_titles", f.failures.last())
            assertEquals(2, f.titleRequests().size)
        }
    }

    @Test fun encryptedPreviewReopensForVerifiedAccountButSignInAgainClearsOldScope() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            val expected = success(f.repository.platformTitles(id(101)))
            val reopened = f.reopen()
            reopened.initialize()
            val titlesBefore = f.titleRequests().size
            assertEquals(expected, success(reopened.platformTitles(id(101))))
            assertEquals(titlesBefore, f.titleRequests().size)
            reopened.connectPassword(INPUT, "fixture", "fixture-password")
            success(reopened.platformTitles(id(101)))
            assertEquals(titlesBefore + 1, f.titleRequests().size)
            reopened.signOut()
            assertTrue(reopened.platformTitles(id(101)) is OperationResult.Failure)
        }
    }

    @Test fun multiGenreAndActorCatalogPagesRetainEveryFilterInTheSdkRequestAndCacheIdentity() = runBlocking(Dispatchers.IO) {
        Fixture().use { f ->
            f.connect()
            val query = CatalogQuery(Destination.BROWSE, BrowseFilter(genres = setOf("Drama", "Comedy"), year = 2026), personId = id(801))
            f.repository.showCatalog(query)
            assertEquals(ContentStatus.READY, f.repository.catalog.value.status)
            val request = f.titleRequests().last()
            assertEquals(listOf("Comedy", "Drama"), request.url.queryParameterValues("genres"))
            assertEquals(id(801), request.url.queryParameter("personIds"))
            assertEquals("2026", request.url.queryParameter("years"))
            assertNull(request.url.queryParameter("parentId"))
            assertNotNull(f.repository.cachedCatalog(query))
            assertNull(f.repository.cachedCatalog(query.copy(personId = id(802))))
            f.repository.showCatalog(query.copy(filter = query.filter.copy(genres = linkedSetOf("Comedy", "Drama"))))
            assertEquals(1, f.titleRequests().size)
            f.repository.showCatalog(CatalogQuery())
            assertNull(f.titleRequests().last().url.queryParameter("personIds"))
            assertTrue(f.titleRequests().last().url.queryParameterValues("genres").isEmpty())
        }
    }

    private class Fixture(val extra: (Request) -> InterceptedSdkTransport.FixtureResponse? = { null }) : Closeable {
        val base: Context = ApplicationProvider.getApplicationContext()
        val directory = File(base.cacheDir, "platform-${UUID.randomUUID()}").apply { mkdirs() }
        val context = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = directory
        }
        val scopes = CopyOnWriteArrayList<CoroutineScope>()
        val requests = CopyOnWriteArrayList<Request>()
        val failures = CopyOnWriteArrayList<String>()
        val transport = InterceptedSdkTransport { request ->
            requests += request
            extra(request) ?: when (request.url.encodedPath) {
                "/jelly/System/Info/Public" -> response("""{"Version":"10.11.0","Id":"fixture"}""")
                "/jelly/Users/AuthenticateByName" -> response("""{"User":$USER,"AccessToken":"fixture-token"}""")
                "/jelly/Users/Me" -> response(USER)
                "/jelly/UserViews" -> page(emptyList())
                "/jelly/Items" -> if (metadata(request)) page(listOf(directory(101, "Netflix Movies"), directory(102, "Netflix Series"),
                    directory(103, "Prime Video"))) else page(listOf(movie(if (request.url.queryParameter("parentId") == id(102)) 202 else 201)))
                else -> throw IOException("Unexpected local fixture endpoint")
            }
        }
        val repository = reopen()
        fun reopen(): JellyfinMediaRepository {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }
            return JellyfinMediaRepository(context, scope, onConnectionDiagnostic = { stage, failure -> if (failure != null) failures += stage },
                apiClientFactory = { url, token -> transport.createApi(context, url, token) },
                catalogLoadOptions = CatalogLoadOptions(24, 20_000, 0, 0))
        }
        suspend fun connect() = repository.connectPassword(INPUT, "fixture", "fixture-password")
        fun titleRequests() = requests.filter { it.url.encodedPath == "/jelly/Items" && !metadata(it) }
        override fun close() { scopes.forEach { it.cancel() }; transport.close(); directory.deleteRecursively() }
    }

    private companion object {
        const val INPUT = "https://www.mojaloss.stream/jelly"
        const val USER = """{"Id":"00000000-0000-0000-0000-000000000042","Name":"Fixture","HasPassword":false,"HasConfiguredPassword":false,"HasConfiguredEasyPassword":false}"""
        fun id(value: Int) = UUID(0, value.toLong()).toString()
        fun metadata(request: Request) = request.url.encodedPath == "/jelly/Items" && request.url.queryParameterValues("includeItemTypes").contains("Folder")
        fun directory(value: Int, name: String, type: String = "Folder") = """{"Id":"${id(value)}","Name":"$name","Type":"$type"}"""
        fun movie(value: Int) = """{"Id":"${id(value)}","Name":"Fixture $value","Type":"Movie","PlayAccess":"Full","ProductionYear":2026,"Genres":["Drama"],"ImageTags":{"Primary":"fixture-image"}}"""
        fun response(body: String) = InterceptedSdkTransport.FixtureResponse(200, body)
        fun page(items: List<String>, total: Int = items.size) = response("""{"Items":[${items.joinToString(",")}],"StartIndex":0,"TotalRecordCount":$total}""")
        fun <T> success(result: OperationResult<T>): T = when (result) {
            is OperationResult.Success -> result.value
            is OperationResult.Failure -> throw AssertionError(result.message)
        }
    }
}
