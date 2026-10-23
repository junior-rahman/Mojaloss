package com.mojaloss.app.design

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w411dp-h914dp-xxhdpi")
class HomeV4PhoneDesignPreviewTest : HomePreviewBase() {
    @Test fun dark() = render("home-4-phone-dark.png", true) { HomeV4(false) }
    @Test fun light() = render("home-4-phone-light.png", false) { HomeV4(false) }
    @Test fun detail() = render("home-4-detail-dark.png", true) { SeriesDetailV4() }
    @Test fun fontScale() = render("home-4-fontscale.png", true) {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, 1.3f)) { HomeV4(false) }
    }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w1233dp-h914dp-xxhdpi")
class HomeV4StatesDesignPreviewTest : HomePreviewBase() {
    @Test fun states() = render("home-4-states.png", true) { HomeV4States() }
}

@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = [35], qualifiers = "w841dp-h673dp-land-xxhdpi")
class HomeV4FoldDesignPreviewTest : HomePreviewBase() {
    @Test fun fold() = render("home-4-fold-dark.png", true) { HomeV4(true) }
}
