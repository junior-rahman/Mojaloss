package com.mojaloss.app.design

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.mojaloss.app.feature.ui.DownloadsScreen
import com.mojaloss.core.model.*
import com.mojaloss.core.ui.MojaLossBackdrop
import com.mojaloss.core.ui.MojaLossColors
import com.mojaloss.core.ui.MojaLossTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders design previews with SAMPLE data (from Juel's Downloads screenshot). Not a real library. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class DownloadsDesignPreviewTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun ep(id: String, name: String, series: String, s: Int, e: Int, mb: Long, status: DownloadStatus = DownloadStatus.READY, done: Long = mb) =
        DownloadItem(id, "sample", MediaTitle(id, name, MediaKind.EPISODE, seriesId = series.lowercase(), seriesTitle = series, seasonNumber = s, episodeNumber = e),
            status, done * 1_000_000, mb * 1_000_000)

    // Sample data. Series names are placeholders: the real rows lacked series names (the bug being fixed).
    private val sample = DownloadLibrary(listOf(
        ep("e4", "Malware", "Sample Series A", 1, 4, 336), ep("e3", "Reboot", "Sample Series A", 1, 3, 335),
        ep("e2", "Theseus", "Sample Series A", 1, 2, 359),
        ep("e1", "No Strings", "No Strings", 1, 1, 798),
        ep("e5", "Episode 2", "No Strings", 1, 2, 780, DownloadStatus.DOWNLOADING, 312),
        DownloadItem("m1", "sample", MediaTitle("m1", "Matchbox: The Movie", MediaKind.MOVIE, year = 2026), DownloadStatus.READY, 1_420_000_000, 1_420_000_000),
    ), initialized = true, ownerKey = "sample", usedBytes = 2_870_000_000, freeBytes = 41_200_000_000)

    @androidx.compose.runtime.Composable private fun screen() = DownloadsScreen(sample, {}, {}, {}, {}, {}, {}, {})

    private fun render(file: String, dark: Boolean, design: @androidx.compose.runtime.Composable () -> Unit) {
        // ui-test-manifest (host activity) is debug-only; previews render in the debug unit-test run.
        org.junit.Assume.assumeTrue(com.mojaloss.app.BuildConfig.DEBUG)
        rule.setContent {
            MojaLossTheme(darkTheme = dark) {
                MojaLossBackdrop(Modifier.fillMaxSize()) {
                    design()
                    Text("SAMPLE DATA · design preview", Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
                }
            }
        }
        rule.waitForIdle()
        val view = rule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bitmap)) }
        val out = File(System.getProperty("design.out") ?: "build/design", file).apply { parentFile?.mkdirs() }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun downloadsDark() = render("downloads-B.png", true) { screen() }
    @Test fun downloadsLight() = render("downloads-B-light.png", false) { screen() }
}
