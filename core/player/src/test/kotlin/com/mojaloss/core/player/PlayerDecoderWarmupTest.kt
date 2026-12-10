package com.mojaloss.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class PlayerDecoderWarmupTest {
    @Test fun simultaneousVisibleShellsScheduleOneCapabilityQuery() {
        val callers = Executors.newFixedThreadPool(8)
        val barrier = CyclicBarrier(8)
        val scheduled = AtomicInteger()
        val warmup = OnceDecoderInfoWarmup(
            executor = Executor { scheduled.incrementAndGet() },
            warmDecoderInfo = { error("Scheduling must not query on the caller") },
            elapsedRealtimeMs = { 0 }, onEvent = {},
        )
        try {
            val results = (1..8).map {
                callers.submit { barrier.await(5, TimeUnit.SECONDS); warmup.start() }
            }
            results.forEach { it.get(5, TimeUnit.SECONDS) }
            assertEquals(1, scheduled.get())
        } finally { callers.shutdownNow() }
    }

    @Test fun callerReturnsWhileTheBackgroundCapabilityQueryIsStillBlocked() {
        val worker = Executors.newSingleThreadExecutor()
        val queryEntered = CountDownLatch(1)
        val releaseQuery = CountDownLatch(1)
        val queryFinished = CountDownLatch(1)
        val callerReturned = CountDownLatch(1)
        val warmup = OnceDecoderInfoWarmup(worker, {
            queryEntered.countDown()
            try { assertTrue(releaseQuery.await(5, TimeUnit.SECONDS)) }
            finally { queryFinished.countDown() }
        }, elapsedRealtimeMs = { 0 }, onEvent = {})
        val caller = Thread { warmup.start(); callerReturned.countDown() }
        try {
            caller.start()
            assertTrue(queryEntered.await(5, TimeUnit.SECONDS))
            assertTrue(callerReturned.await(5, TimeUnit.SECONDS))
            assertEquals(1L, queryFinished.count)
        } finally {
            releaseQuery.countDown()
            caller.join(5_000)
            worker.shutdownNow()
        }
    }

    @Test fun nonfatalQueryFailureHasBoundedDiagnosticsAndDoesNotScheduleAnotherAttempt() {
        val events = mutableListOf<DecoderWarmupEvent>()
        val queries = AtomicInteger()
        var time = 100L
        val warmup = OnceDecoderInfoWarmup(Executor { it.run() }, {
            queries.incrementAndGet()
            time = 125
            throw IllegalStateException("A private diagnostic must not appear in the event")
        }, elapsedRealtimeMs = { time }, onEvent = events::add)

        warmup.start()
        warmup.start()

        assertEquals(1, queries.get())
        assertEquals(listOf(DecoderWarmupEvent("started", 100),
            DecoderWarmupEvent("error", 125, 25, "IllegalStateException")), events)
    }

    @Test fun executorRejectionIsIsolatedWithoutAnInlineCapabilityQuery() {
        val events = mutableListOf<DecoderWarmupEvent>()
        var queried = false
        val warmup = OnceDecoderInfoWarmup(
            Executor { throw java.util.concurrent.RejectedExecutionException("Private cause") },
            warmDecoderInfo = { queried = true }, elapsedRealtimeMs = { 10 }, onEvent = events::add,
        )

        warmup.start()
        warmup.start()

        assertFalse(queried)
        assertEquals(listOf(DecoderWarmupEvent("dispatch-error", 10,
            errorClass = "RejectedExecutionException")), events)
    }

    @Test fun optionalDiagnosticFailureDoesNotPreventTheCapabilityQuery() {
        var queried = false
        val warmup = OnceDecoderInfoWarmup(Executor { it.run() }, { queried = true },
            elapsedRealtimeMs = { 0 }, onEvent = { throw IllegalStateException("Log unavailable") })

        warmup.start()

        assertTrue(queried)
    }

    @Test fun fatalErrorsAreNotSwallowedAsOptionalWarmupFailures() {
        val fatal = LinkageError("Fatal runtime problem")
        val warmup = OnceDecoderInfoWarmup(Executor { it.run() }, { throw fatal },
            elapsedRealtimeMs = { 0 }, onEvent = {})
        var caught: LinkageError? = null

        try { warmup.start() }
        catch (failure: LinkageError) { caught = failure }

        assertTrue(caught === fatal)
    }
}
