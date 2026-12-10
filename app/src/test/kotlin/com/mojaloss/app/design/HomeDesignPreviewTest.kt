package com.mojaloss.app.design

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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

abstract class HomePreviewBase {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    protected fun render(file: String, dark: Boolean, design: @androidx.compose.runtime.Composable () -> Unit) {
        org.junit.Assume.assumeTrue(com.mojaloss.app.BuildConfig.DEBUG)
        rule.setContent { MojaLossTheme(darkTheme = dark) { MojaLossBackdrop(Modifier.fillMaxSize()) {
            design()
            Text("SAMPLE DATA · design preview", Modifier.align(Alignment.BottomCenter).padding(bottom = 92.dp).background(androidx.compose.ui.graphics.Color(0xCC101814), androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White)
        } } }
        rule.waitForIdle()
        val view = rule.activity.window.decorView.rootView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(android.graphics.Canvas(bitmap)) }
        val out = File(System.getProperty("design.out") ?: "build/design", file).apply { parentFile?.mkdirs() }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class HomePhoneDesignPreviewTest : HomePreviewBase() {
    @Test fun d1Dark() = render("home-1-phone.png", true) { Home1(false) }
    @Test fun d1Light() = render("home-1-phone-light.png", false) { Home1(false) }
    @Test fun d2Dark() = render("home-2-phone.png", true) { Home2(false) }
    @Test fun d2Light() = render("home-2-phone-light.png", false) { Home2(false) }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w841dp-h673dp-land-xxhdpi")
class HomeFoldDesignPreviewTest : HomePreviewBase() {
    @Test fun d1Fold() = render("home-1-fold.png", true) { Home1(true) }
    @Test fun d2Fold() = render("home-2-fold.png", true) { Home2(true) }
}
