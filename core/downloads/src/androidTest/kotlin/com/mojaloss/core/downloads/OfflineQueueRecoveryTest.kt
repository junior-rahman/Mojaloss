package com.mojaloss.core.downloads

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.app.job.JobWorkItem
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mojaloss.core.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/** Real private metadata and Media3 queue; HTTP and platform job/service execution are isolated. */
@RunWith(AndroidJUnit4::class)
class OfflineQueueRecoveryTest {
    private val scope = SessionScope("https://never-contact.example.test/jelly", "fixture-owner", 31)
    private fun source() = DownloadSource(MediaTitle("movie", "Private movie", isPlayable = true),
        "${scope.serverUrl}/Items/movie/Download?mediaSourceId=source", scope,
        expectedBytes = 64L, mimeType = "video/mp4", mediaSourceId = "source")

    @Test fun repeatedAdmissionKeepsOneQueueRowAndCannotWriteAnotherAccountsNamespace() = runBlocking {
        val submits = AtomicInteger()
        fixture(DownloadRuntimeEnvironment(networkUsable = { false }, submit = { manager, request, reason ->
            submits.incrementAndGet(); manager.addDownload(request, reason)
        })) { runtime, directory ->
            runtime.setOwner(scope)
            runtime.initialize()
            assertTrue(runtime.enqueue(source()) is OperationResult.Success)
            await(runtime) { it.items.size == 1 }
            assertTrue(runtime.enqueue(source()) is OperationResult.Success)
            assertEquals(1, submits.get())
            assertEquals(1, DownloadStore(directory).read().first.size)
            assertTrue(runtime.enqueue(source().copy(mediaSourceId = "other-source",
                url = "${scope.serverUrl}/Items/movie/Download?mediaSourceId=other-source")) is OperationResult.Failure)
            runtime.setOwner(scope.copy(accountId = "another-owner", generation = 32))
            val denied = runtime.enqueue(source())
            assertTrue(denied is OperationResult.Failure && denied.denied)
            assertEquals(1, submits.get())
            assertEquals(downloadOwnerKey(scope), DownloadStore(directory).read().first.single().owner)
        }
    }

    @Test fun metadataWriteFailureLeavesNoMemoryOnlyRowOrManagerSubmission() = runBlocking {
        val submits = AtomicInteger()
        fixture(DownloadRuntimeEnvironment(networkUsable = { false }, submit = { _, _, _ -> submits.incrementAndGet() })) { runtime, directory ->
            runtime.setOwner(scope); runtime.initialize()
            val obstruction = File(directory, "library.json.partial").apply { mkdirs() }
            try {
                assertTrue(runtime.enqueue(source()) is OperationResult.Failure)
                assertEquals(0, submits.get())
                assertTrue(DownloadStore(directory).read().first.isEmpty())
                assertTrue(runtime.library.value.items.isEmpty())
            } finally { obstruction.deleteRecursively() }
            assertTrue(runtime.enqueue(source()) is OperationResult.Success)
            assertEquals(1, submits.get())
            assertEquals(1, DownloadStore(directory).read().first.size)
        }
    }

    @Test fun queueAndRetryFailuresRemainVisiblePausedAndRetainTheirDurableIdentity() = runBlocking {
        val submits = AtomicInteger()
        fixture(DownloadRuntimeEnvironment(networkUsable = { false }, submit = { _, _, _ ->
            submits.incrementAndGet(); throw IOException("private-fixture-only-detail")
        })) { runtime, directory ->
            runtime.setOwner(scope); runtime.initialize()
            assertTrue(runtime.enqueue(source()) is OperationResult.Failure)
            val first = await(runtime) { it.items.singleOrNull()?.status == DownloadStatus.ERROR }.items.single()
            assertFalse(first.message.orEmpty().contains("private-fixture-only-detail"))
            val saved = DownloadStore(directory).read().first.single()
            assertTrue(saved.userPaused)
            runtime.retry(first.id)
            withTimeout(10_000) { while (submits.get() < 2) delay(10) }
            withTimeout(10_000) { while (DownloadStore(directory).read().first.single().let { !it.userPaused || it.problem == null }) delay(10) }
            await(runtime) { it.items.singleOrNull()?.status == DownloadStatus.ERROR }
            val retried = DownloadStore(directory).read().first.single()
            assertEquals(saved.id, retried.id)
            assertEquals(saved.fingerprint, retried.fingerprint)
            assertTrue(retried.userPaused)
            assertNotNull(retried.problem)
        }
    }

    @Test fun savedPreferencesNormalizeAndPersistAcrossRuntimeRestart() = runBlocking {
        val context = fixtureContext()
        val directory = File(context.noBackupFilesDir, "offline-media")
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val environment = DownloadRuntimeEnvironment(networkUsable = { false })
        var runtime = OfflineDownloads(context, parent, { null }, environment)
        try {
            runtime.initialize()
            runtime.updateSettings(DownloadSettings(wifiOnly = false, storageLimitBytes = 50L * DownloadStorageBudget.GIB))
            await(runtime) { !it.settings.wifiOnly && it.settings.storageLimitBytes == DownloadStorageBudget.MAX_BYTES }
            runtime.release()
            runtime = OfflineDownloads(context, parent, { null }, environment)
            runtime.initialize()
            await(runtime) { it.initialized && it.settings.storageLimitBytes == DownloadStorageBudget.MAX_BYTES }
            assertFalse(runtime.library.value.settings.wifiOnly)
            runtime.updateSettings(DownloadSettings(storageLimitBytes = 1L))
            await(runtime) { it.settings.storageLimitBytes == DownloadStorageBudget.MIN_BYTES }
            assertEquals(DownloadStorageBudget.MIN_BYTES, DownloadStore(directory).read().second.storageLimitBytes)
        } finally { runtime.release(); parent.cancel(); context.root.deleteRecursively() }
    }

    @Test fun unreadableMetadataReportsTheListStageAndLeavesExistingFilesUntouched() = runBlocking {
        fixture(DownloadRuntimeEnvironment(networkUsable = { false })) { runtime, directory ->
            directory.mkdirs()
            val list = File(directory, "library.json").apply { writeText("{broken-private-fixture") }
            val savedVideo = File(directory, "media/existing-fixture").apply { parentFile?.mkdirs(); writeText("retained") }
            runtime.initialize()
            assertTrue(runtime.library.value.message.orEmpty().contains("list"))
            assertFalse(runtime.library.value.message.orEmpty().contains("broken-private-fixture"))
            assertEquals("{broken-private-fixture", list.readText())
            assertEquals("retained", savedVideo.readText())
        }
    }

    @Test fun unavailableCacheIndexDoesNotMisreportInsufficientStorage() = runBlocking {
        fixture(DownloadRuntimeEnvironment(networkUsable = { false })) { runtime, directory ->
            directory.mkdirs()
            File(directory, "media").writeText("fixture-obstruction")
            runtime.initialize()
            val message = runtime.library.value.message.orEmpty()
            assertTrue(message, message.contains("index"))
            assertFalse(message.contains("Free some space"))
            assertEquals("fixture-obstruction", File(directory, "media").readText())
        }
    }

    private suspend fun await(runtime: OfflineDownloads, predicate: (DownloadLibrary) -> Boolean): DownloadLibrary =
        withTimeout(10_000) { runtime.library.first(predicate) }

    private suspend fun fixture(environment: DownloadRuntimeEnvironment,
        action: suspend (OfflineDownloads, File) -> Unit) {
        val context = fixtureContext()
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val runtime = OfflineDownloads(context, parent, { owner ->
            if (owner == downloadOwnerKey(scope)) DownloadAuthorization(scope, emptyMap()) else null
        }, environment)
        try { action(runtime, File(context.noBackupFilesDir, "offline-media")) }
        finally { runtime.release(); parent.cancel(); context.root.deleteRecursively() }
    }
    private fun fixtureContext(): PrivateFixtureContext {
        val base = ApplicationProvider.getApplicationContext<Context>()
        return PrivateFixtureContext(base, File(base.noBackupFilesDir, "offline-queue-${UUID.randomUUID()}"))
    }
    private class PrivateFixtureContext(base: Context, val root: File) : ContextWrapper(base) {
        private val fixtureJobs = RecordingJobScheduler(ComponentName(this, OfflineResumeJobService::class.java))
        private var serviceStarts = 0
        private var foregroundServiceStarts = 0
        private var lastServiceIntent: Intent? = null

        override fun getApplicationContext(): Context = this
        override fun getSystemService(name: String): Any? =
            if (name == Context.JOB_SCHEDULER_SERVICE) fixtureJobs else super.getSystemService(name)
        override fun startService(service: Intent): ComponentName = recordServiceStart(service, foreground = false)
        override fun startForegroundService(service: Intent): ComponentName = recordServiceStart(service, foreground = true)

        @Synchronized
        private fun recordServiceStart(intent: Intent, foreground: Boolean): ComponentName {
            val expected = ComponentName(this, OfflineDownloadService::class.java)
            check(intent.component == expected) { "Unexpected service component in queue fixture" }
            if (foreground) foregroundServiceStarts++ else serviceStarts++
            lastServiceIntent = Intent(intent)
            return expected
        }

        override fun getNoBackupFilesDir(): File = root.apply { mkdirs() }
        override fun getDatabasePath(name: String): File = File(root, "databases/$name").apply { parentFile?.mkdirs() }
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?): SQLiteDatabase =
            SQLiteDatabase.openOrCreateDatabase(getDatabasePath(name), factory)
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?, errorHandler: DatabaseErrorHandler?): SQLiteDatabase =
            SQLiteDatabase.openDatabase(getDatabasePath(name).path, factory, SQLiteDatabase.CREATE_IF_NECESSARY, errorHandler)
    }

    /** Records actual scheduler requests without registering persisted OS jobs. */
    private class RecordingJobScheduler(private val expectedService: ComponentName) : JobScheduler() {
        private val jobs = linkedMapOf<Int, JobInfo>()
        private var scheduleCalls = 0
        private var cancellationCalls = 0

        @Synchronized
        override fun schedule(job: JobInfo): Int {
            check(job.id == WifiDownloadScheduler.JOB_ID && job.service == expectedService) {
                "Unexpected job component or ID in queue fixture"
            }
            scheduleCalls++
            jobs[job.id] = job
            return RESULT_SUCCESS
        }

        override fun enqueue(job: JobInfo, work: JobWorkItem): Int =
            error("Queue fixtures do not enqueue framework JobWorkItems")

        @Synchronized
        override fun cancel(jobId: Int) {
            check(jobId == WifiDownloadScheduler.JOB_ID) { "Unexpected cancelled job ID in queue fixture" }
            cancellationCalls++
            jobs.remove(jobId)
        }

        @Synchronized
        override fun cancelAll() { cancellationCalls++; jobs.clear() }

        @Synchronized
        override fun getAllPendingJobs(): MutableList<JobInfo> = jobs.values.toMutableList()

        @Synchronized
        override fun getPendingJob(jobId: Int): JobInfo? = jobs[jobId]
    }
}
