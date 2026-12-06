package com.mojaloss.app

import android.util.Log
import androidx.test.platform.graphics.HardwareRendererCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** Owns native drawing for the entire enclosed Activity/Compose fixture lifetime. */
class NativeFixtureDrawingRule : TestRule {
    var originalDrawingEnabled: Boolean? = null
        private set

    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val original = HardwareRendererCompat.isDrawingEnabled()
            originalDrawingEnabled = original
            var primaryFailure: Throwable? = null
            try {
                HardwareRendererCompat.setDrawingEnabled(true)
                val enabled = HardwareRendererCompat.isDrawingEnabled()
                Log.i("NativeFixtureDrawing", "before original=$original enabled=$enabled test=${description.displayName}")
                assertTrue("Native fixture drawing must be enabled before Activity/content creation", enabled)
                base.evaluate()
            } catch (failure: Throwable) {
                primaryFailure = failure
                throw failure
            } finally {
                try {
                    HardwareRendererCompat.setDrawingEnabled(original)
                    val restored = HardwareRendererCompat.isDrawingEnabled()
                    Log.i("NativeFixtureDrawing", "after original=$original restored=$restored test=${description.displayName}")
                    assertEquals("Native fixtures restore their prior drawing state after teardown", original, restored)
                } catch (cleanupFailure: Throwable) {
                    val primary = primaryFailure
                    if (primary == null) throw cleanupFailure
                    if (primary !== cleanupFailure) primary.addSuppressed(cleanupFailure)
                }
            }
        }
    }
}
