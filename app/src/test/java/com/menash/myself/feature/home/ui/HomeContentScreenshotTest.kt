package com.menash.myself.feature.home.ui

import androidx.compose.ui.test.junit4.createComposeRule
import com.menash.myself.testing.DarkQualifiers
import com.menash.myself.testing.HomeContentAtFixedClock
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.captureR2Screen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * HomeContent goldens. Font scale is a [com.menash.myself.testing.ProvideR2FontScale] override;
 * see [com.menash.myself.testing.captureR2Screen]. Clock and name come from [com.menash.myself.testing.FixedClock].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class HomeContentScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun homeEmpty_light_font10() = capture(darkTheme = false, fontScale = 1.0f)

    @Test
    fun homeEmpty_light_font13() = capture(darkTheme = false, fontScale = 1.3f)

    @Test
    @Config(sdk = [36], qualifiers = DarkQualifiers)
    fun homeEmpty_dark_font10() = capture(darkTheme = true, fontScale = 1.0f)

    @Test
    @Config(sdk = [36], qualifiers = DarkQualifiers)
    fun homeEmpty_dark_font13() = capture(darkTheme = true, fontScale = 1.3f)

    private fun capture(darkTheme: Boolean, fontScale: Float) {
        composeRule.captureR2Screen(darkTheme = darkTheme, fontScale = fontScale) {
            HomeContentAtFixedClock()
        }
    }
}
