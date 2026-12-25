package com.menash.myself.feature.money.ui

import androidx.compose.ui.test.junit4.createComposeRule
import com.menash.myself.feature.money.MoneySamples
import com.menash.myself.feature.money.buildInvestmentsView
import com.menash.myself.feature.money.domain.InvestmentData
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.captureR2Screen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "תיק השקעות" goldens: the made-up portfolio of [MoneySamples], and the screen before any file. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class InvestmentsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val view = buildInvestmentsView(
        InvestmentData(MoneySamples.trades, MoneySamples.investFlows, MoneySamples.investEvents, MoneySamples.chomeshPayments, MoneySamples.investQuote),
    )

    @Test fun investments_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) { InvestmentsContent(view, {}) }
    @Test fun investments_font13() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.3f) { InvestmentsContent(view, {}) }
    @Test fun investmentsEmpty_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) { InvestmentsContent(null, {}) }
}
