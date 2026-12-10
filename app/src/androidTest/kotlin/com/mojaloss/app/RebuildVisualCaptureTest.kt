package com.mojaloss.app

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.Window
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.platform.graphics.HardwareRendererCompat
import com.mojaloss.app.feature.ui.*
import com.mojaloss.core.model.*
import com.mojaloss.core.ui.MojaLossTheme
import com.mojaloss.core.ui.motion.LocalMotionPolicy
import com.mojaloss.core.ui.motion.MotionPolicy
import org.junit.Assert.*
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

/** Native screenshots of rebuilt UI, using only pinned debug artwork and fixture data. */
class RebuildVisualCaptureTest {
    val compose = createComposeRule()
    private val nativeDrawing = NativeFixtureDrawingRule()
    @get:Rule val rules = RuleChain.outerRule(nativeDrawing).around(compose)
    private var fixtureDark = false
    private var fixtureFontScale = Float.NaN
    private var captureSequence = 0

    @Test fun homePlatformAndTrendingBothThemesAtTwoHundredPercent() {
        val dark = mutableStateOf(false)
        val opened = mutableListOf<String>()
        compose.setContent { Fixture(dark.value) {
            HomeScreen(EMPTY, { opened += it.id }, {}, resumeState = HomeResumeState(ContentStatus.READY),
                platformState = PlatformCollectionsState(ContentStatus.READY, listOf(NETFLIX)),
                platformPreviewState = PlatformPreviewState(NETFLIX.id, ContentStatus.READY, listOf(MOVIE)),
                onPlatformPreviewRequested = { _, _ -> }, onPlatformSelected = {},
                shelfStates = mapOf(HomeShelfKind.TRENDING to HomeShelfState(ContentStatus.READY, listOf(MOVIE),
                    selectedSource = PlatformCollection("fixture-trending", "Trending"))))
        } }
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            val label = if (theme) "dark" else "light"
            compose.onNodeWithTag("home-catalog").performScrollToNode(hasText("Streaming platforms"))
            compose.onNodeWithText("Streaming platforms").assertIsDisplayed()
            compose.onNodeWithTag("platform-NETFLIX").assertIsDisplayed()
            compose.onNodeWithTag("platform-title-fixture-low-tide").performScrollTo().assertIsDisplayed()
            assertCaptionInsideArtwork("poster-caption-fixture-low-tide", "poster-artwork-fixture-low-tide")
            awaitSunsetArtwork("poster-artwork-fixture-low-tide")
            capture("home-platform-$label-200percent")
            compose.onNodeWithTag("home-catalog").performScrollToNode(hasTestTag("shelf-TRENDING"))
            compose.onNodeWithText("Trending").assertIsDisplayed()
            compose.onNodeWithTag("trending-card-fixture-low-tide").assertIsDisplayed()
            val card = compose.onNodeWithTag("trending-card-fixture-low-tide").fetchSemanticsNode().boundsInRoot
            val caption = compose.onNodeWithTag("trending-caption-fixture-low-tide", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue("Trending caption remains within its artwork", caption.bottom <= card.bottom + 1f && caption.top >= card.top)
            capture("home-trending-$label-200percent")
        }
    }

    @Test fun titleAndSavePendingBothThemesAtTwoHundredPercent() {
        val dark = mutableStateOf(false)
        var saves = 0
        compose.setContent { Fixture(dark.value) {
            TitleScreen(MOVIE, FavoriteState(pending = true, desired = true), emptyList(), {}, { saves++ }, {}, {}, {})
        } }
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            compose.onNodeWithTag("details-title").performScrollTo().assertTextEquals("Low Tide")
            compose.onNodeWithTag("details-save").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
            compose.onNodeWithTag("details-save-feedback").performScrollTo().assertTextEquals("Saving…").assertIsDisplayed()
            val card = compose.onNodeWithTag("details-artwork").fetchSemanticsNode().boundsInRoot
            val save = compose.onNodeWithTag("details-save").fetchSemanticsNode().boundsInRoot
            assertTrue("Save action stays within the title's artwork panel", save.left >= card.left && save.right <= card.right)
            compose.runOnIdle { assertEquals("Pending Save has no duplicate writes", 0, saves) }
            capture("title-save-pending-${if (theme) "dark" else "light"}-200percent")
        }
    }

    @Test fun narrowCastHeaderRetainsActorNameWithLongSubtitleInBothThemes() {
        val dark = mutableStateOf(false)
        compose.setContent { Fixture(dark.value) {
            Box(Modifier.widthIn(max = 300.dp).fillMaxHeight()) {
                BrowseScreen(EMPTY.copy(query = CatalogQuery(Destination.BROWSE, personId = "fixture-person")),
                    BrowseFilter(), {}, {}, heading = "Local Actor", onClose = {},
                    subtitle = "Movies and series featuring the exact selected cast member from this connected server")
            }
        } }
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            val actor = compose.onNodeWithText("Local Actor").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val filters = compose.onNodeWithText("Filters").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            compose.onNodeWithContentDescription("Back to Home").assertIsDisplayed()
            assertTrue("Actor name keeps measured space alongside Filters", actor.width > 20f && actor.right <= filters.left)
            compose.onNodeWithText("Movies and series featuring", substring = true).assertIsDisplayed()
            capture("cast-header-narrow-${if (theme) "dark" else "light"}-200percent")
        }
    }

    @Test fun multiGenreSheetBothThemesAtTwoHundredPercent() {
        val dark = mutableStateOf(false)
        val applied = mutableStateOf(BrowseFilter(genres = setOf("Drama", "Mystery")))
        val options = listOf("Drama", "Mystery", "Comedy", "Science Fiction")
        val commits = mutableListOf<BrowseFilter>()
        compose.setContent { Fixture(dark.value) {
            BrowseScreen(EMPTY, applied.value, { applied.value = it; commits += it }, {}, genreOptions = options)
        } }
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            compose.onNodeWithText("Filters · 1").performClick()
            compose.onNodeWithTag("selected-genres").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("genre-option-Drama").assertIsSelected()
            compose.onNodeWithTag("genre-option-Mystery").assertIsSelected()
            compose.onNodeWithText("Select multiple genres. Titles can match any selected genre.").assertIsDisplayed()
            capture("multi-genre-selection-${if (theme) "dark" else "light"}-200percent",
                compose.onNodeWithTag("browse-filter-options"))
            compose.onNodeWithText("Apply filters").performScrollTo().assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithText("Cancel").performScrollTo().assertIsDisplayed()
            capture("multi-genre-actions-${if (theme) "dark" else "light"}-200percent",
                compose.onNodeWithTag("browse-filter-options"))
            compose.onNodeWithText("Cancel").performClick()
            compose.runOnIdle { assertTrue("Visual inspection must not commit a draft", commits.isEmpty()) }
        }
    }

    @Test fun actualProfileFieldsAndMissingFieldsBothThemesAtTwoHundredPercent() {
        val dark = mutableStateOf(false)
        var refreshes = 0
        compose.setContent { Fixture(dark.value) {
            Box(Modifier.padding(16.dp)) {
                ServerProfileSection(ServerProfileState(ContentStatus.READY,
                    ServerProfile("fixture-only", "Juel Hossain", lastLoginAtEpochMs = 1_760_000_000_000L,
                        lastActiveAtEpochMs = 1_760_000_060_000L))) { refreshes++ }
            }
        } }
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark.value = theme }
            compose.onNodeWithText("Juel Hossain").assertIsDisplayed()
            compose.onNodeWithText("Last sign-in").assertIsDisplayed()
            compose.onNodeWithText("Last active").assertIsDisplayed()
            compose.onNodeWithTag("server-profile-refresh").assertIsDisplayed().assertIsEnabled()
            compose.onNodeWithText("Administrator").assertDoesNotExist()
            compose.onNodeWithText("Member").assertDoesNotExist()
            val results = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText("Juel Hossain").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            assertFalse("Available profile name must wrap without clipping", results.single().hasVisualOverflow)
            capture("profile-${if (theme) "dark" else "light"}-200percent")
        }
        compose.runOnIdle { assertEquals(0, refreshes) }
    }

    @Composable
    private fun Fixture(dark: Boolean, content: @Composable () -> Unit) {
        val physical = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(physical.density, 2f),
            LocalMotionPolicy provides MotionPolicy(false)) {
            val fontScale = LocalDensity.current.fontScale
            SideEffect { fixtureDark = dark; fixtureFontScale = fontScale }
            MojaLossTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
    }

    private fun assertCaptionInsideArtwork(captionTag: String, artTag: String) {
        val artwork = compose.onNodeWithTag(artTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val caption = compose.onNodeWithTag(captionTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("Bottom caption stays over the artwork", caption.top > artwork.top && caption.bottom <= artwork.bottom + 1f)
        assertTrue("Caption has visible text space", caption.width > 20f && caption.height > 20f)
    }

    /** A sunset's warm pixels distinguish the pinned artwork from the green fallback. */
    private fun awaitSunsetArtwork(tag: String) {
        compose.waitUntil(15_000) {
            val frame = captureNativePixels(compose.onNodeWithTag(tag, useUnmergedTree = true), "artwork:$tag")
            try {
                var warmPixels = 0
                for (x in 0 until frame.bitmap.width step 9) for (y in 0 until frame.bitmap.height step 9) {
                    val color = frame.bitmap.getPixel(x, y)
                    if (android.graphics.Color.red(color) > android.graphics.Color.green(color) + 20 &&
                        android.graphics.Color.red(color) > android.graphics.Color.blue(color) + 35) warmPixels++
                }
                warmPixels > 12
            } finally { frame.bitmap.recycle() }
        }
    }

    private fun capture(label: String, target: SemanticsNodeInteraction = compose.onRoot(useUnmergedTree = true)) {
        compose.waitForIdle()
        var theme = ""
        var fontScale = Float.NaN
        compose.runOnIdle {
            theme = if (fixtureDark) "dark" else "light"
            fontScale = fixtureFontScale
            assertEquals("Visual fixture retains 200 percent font scale", 2f, fontScale, 0f)
        }
        val directory = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir,
            "rebuild-0.1.11-local-fixtures").apply { mkdirs() }
        val frame = captureNativePixels(target, "capture:$label")
        val bitmap = frame.bitmap
        try {
            assertTrue("Native capture must have measured dimensions", bitmap.width > 100 && bitmap.height > 100)
            val sampled = buildSet {
                for (y in 0 until bitmap.height step 11) for (x in 0 until bitmap.width step 11) add(bitmap.getPixel(x, y))
            }
            assertTrue("Native screenshot must contain nonblank UI pixels", sampled.size > 12)
            File(directory, "$label.png").outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            File(directory, "$label.txt").writeText("app=${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                "class=${javaClass.name}\nfont_scale=$fontScale\ntheme=$theme\n" +
                "capture_method=Compose.captureToImage.WindowPixelCopy\n" +
                "capture_budget_ms=2000\ncapture_elapsed_ns=${frame.elapsedNs}\n" +
                "capture_deadline_semantics=MEASURED_RETURN_ASSERTION_LATE_RESULT_FAILS\n" +
                "capture_timing_scope=COMPOSE_FORCE_REDRAW_WINDOW_PIXELCOPY_READBACK_WITH_DIAGNOSTICS\n" +
                "capture_order=PUBLIC_COMPOSE_WINDOW_CAPTURE_THEN_READBACK\npixel_format=ARGB_8888\n" +
                "native_phase_detail=COMBINED_PUBLIC_CAPTURE_CALL\n" +
                "drawing_lifecycle=NativeFixtureDrawingRule.OuterRuleChain\n" +
                "drawing_enabled_initial=${nativeDrawing.originalDrawingEnabled}\ndrawing_enabled_before_capture=${frame.drawingEnabled}\n" +
                "power_interactive_before_capture=${frame.interactive}\nkeyguard_locked_before_capture=${frame.keyguardLocked}\n" +
                "window_capture_start_ns=${frame.windowCaptureStartNs}\nwindow_capture_end_ns=${frame.windowCaptureEndNs}\n" +
                "readback_end_ns=${frame.readbackEndNs}\n" +
                "capture_window_kind=${frame.windowKind}\nwindow_width=${frame.windowWidth}\nwindow_height=${frame.windowHeight}\n" +
                "root_window_x=${frame.originX}\nroot_window_y=${frame.originY}\n" +
                "sdk_int=${Build.VERSION.SDK_INT}\nwindow_hardware_accelerated=${frame.hardwareAccelerated}\n" +
                "buffer_config=${bitmap.config}\npopup_fallback=REJECTED\n" +
                "crop_left=${frame.crop.left}\ncrop_top=${frame.crop.top}\n" +
                "crop_right=${frame.crop.right}\ncrop_bottom=${frame.crop.bottom}\n" +
                "width=${bitmap.width}\nheight=${bitmap.height}\n" +
                "synchronization=Compose.waitForIdle+captureToImage.forceRedraw\n" +
                "presented_theme_verification=REQUIRES_VISUAL_REVIEW\n" +
                "status=NONBLANK_NATIVE_LOCAL_FIXTURE\nsampled_colors=${sampled.size}\n" +
                "Pinned debug artwork and local fixture state only; no live account, service or physical Fold verification.\n")
        } finally { bitmap.recycle() }
    }

    /** Pinned Compose uses the target Activity/dialog Window and native PixelCopy on this path. */
    private fun captureNativePixels(target: SemanticsNodeInteraction, purpose: String): NativeCapture {
        compose.waitForIdle()
        val node = target.fetchSemanticsNode()
        val ancestors = generateSequence(node) { it.parent }.toList()
        // Popup capture uses UiAutomation in pinned Compose. Never label that fallback as Window PixelCopy.
        assertFalse("Window capture does not accept the popup display-screenshot fallback",
            ancestors.any { it.config.contains(SemanticsProperties.IsPopup) })
        val dialog = ancestors.any { it.config.contains(SemanticsProperties.IsDialog) }
        val view = (node.root as? ViewRootForTest)?.view
            ?: error("Capture target has no native View root")
        val origin = IntArray(2)
        var windowWidth = 0
        var windowHeight = 0
        var hardwareAccelerated = false
        compose.runOnUiThread {
            val window = if (dialog) requireNotNull(dialogWindow(view)) {
                "Dialog capture must resolve the target's DialogWindowProvider"
            } else activityWindow(view.context)
            view.getLocationInWindow(origin)
            val decor = window.decorView
            windowWidth = decor.width
            windowHeight = decor.height
            hardwareAccelerated = decor.isHardwareAccelerated
        }
        val bounds = node.boundsInRoot
        val crop = Rect(bounds.left.roundToInt() + origin[0], bounds.top.roundToInt() + origin[1],
            bounds.right.roundToInt() + origin[0], bounds.bottom.roundToInt() + origin[1])
        assertTrue("Native Window must have measured dimensions", windowWidth > 0 && windowHeight > 0)
        assertTrue("Measured capture crop must fit its own native Window",
            crop.width() > 0 && crop.height() > 0 && crop.left >= 0 && crop.top >= 0 &&
                crop.right <= windowWidth && crop.bottom <= windowHeight)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val interactive = context.getSystemService(PowerManager::class.java)?.isInteractive?.toString() ?: "UNAVAILABLE"
        val keyguardLocked = context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked?.toString() ?: "UNAVAILABLE"
        val drawingEnabled = HardwareRendererCompat.isDrawingEnabled()
        assertTrue("Native fixture drawing remains enabled before capture", drawingEnabled)
        val windowKind = if (dialog) "DIALOG" else "ACTIVITY"
        val sequence = ++captureSequence
        Log.i("RebuildCaptureTrace", "capture=$sequence purpose=$purpose state interactive=$interactive " +
            "keyguard_locked=$keyguardLocked drawing_enabled=$drawingEnabled window=$windowKind " +
            "window_width=$windowWidth window_height=$windowHeight root_window_x=${origin[0]} root_window_y=${origin[1]} " +
            "crop=$crop hardware_accelerated=$hardwareAccelerated sdk=${Build.VERSION.SDK_INT} " +
            "theme=${if (fixtureDark) "dark" else "light"} font_scale=$fixtureFontScale")
        val started = SystemClock.elapsedRealtimeNanos()
        fun phase(name: String, details: String = "") {
            Log.i("RebuildCaptureTrace", "capture=$sequence purpose=$purpose phase=$name " +
                "elapsed_ns=${SystemClock.elapsedRealtimeNanos() - started} $details")
        }
        var readable: Bitmap? = null
        var transferred = false
        try {
            phase("window-capture-before")
            val windowCaptureStartNs = SystemClock.elapsedRealtimeNanos() - started
            // This public call owns its destination until PixelCopy completes. On internal timeout
            // no destination escapes to us, so we cannot recycle an in-flight native buffer.
            readable = target.captureToImage().asAndroidBitmap()
            val windowCaptureEndNs = SystemClock.elapsedRealtimeNanos() - started
            phase("window-capture-after", "config=${readable.config} width=${readable.width} height=${readable.height}")
            assertEquals("Native pixel sampling requires ARGB_8888", Bitmap.Config.ARGB_8888, readable.config)
            assertEquals("Window PixelCopy width matches the measured target crop", crop.width(), readable.width)
            assertEquals("Window PixelCopy height matches the measured target crop", crop.height(), readable.height)
            readable.getPixel(0, 0) // Include an actual software-pixel readback in the aggregate budget.
            val readbackEndNs = SystemClock.elapsedRealtimeNanos() - started
            phase("readback-after")
            val elapsedNs = SystemClock.elapsedRealtimeNanos() - started
            assertTrue("Native frame fence, Window PixelCopy and readback must finish within 2000 ms; took $elapsedNs ns",
                elapsedNs <= 2_000_000_000L)
            transferred = true
            return NativeCapture(readable, windowWidth, windowHeight, origin[0], origin[1], crop, elapsedNs,
                windowCaptureStartNs, windowCaptureEndNs, readbackEndNs, windowKind, hardwareAccelerated,
                drawingEnabled, interactive, keyguardLocked)
        } finally {
            // A completed but late public call fails above; only its returned bitmap is ours to recycle.
            if (!transferred) readable?.recycle()
        }
    }

    private fun dialogWindow(view: View): Window? =
        (view as? DialogWindowProvider)?.window ?: (view.parent as? View)?.let(::dialogWindow)

    private fun activityWindow(context: Context): Window = when (context) {
        is Activity -> context.window
        is ContextWrapper -> activityWindow(context.baseContext)
        else -> error("Capture target requires an Activity Window")
    }

    private data class NativeCapture(val bitmap: Bitmap, val windowWidth: Int, val windowHeight: Int,
        val originX: Int, val originY: Int, val crop: Rect, val elapsedNs: Long,
        val windowCaptureStartNs: Long, val windowCaptureEndNs: Long, val readbackEndNs: Long,
        val windowKind: String, val hardwareAccelerated: Boolean, val drawingEnabled: Boolean,
        val interactive: String, val keyguardLocked: String)

    private companion object {
        val EMPTY = CatalogSnapshot(ContentStatus.READY, isComplete = false)
        val NETFLIX = PlatformCollection("fixture-netflix", "Netflix")
        val MOVIE = MediaTitle("fixture-low-tide", "Low Tide", year = 2025, genre = "Drama", runtimeMs = 5_280_000,
            isPlayable = true, posterUrl = "file:///android_asset/low-tide.png", backdropUrl = "file:///android_asset/low-tide.png")
    }
}
