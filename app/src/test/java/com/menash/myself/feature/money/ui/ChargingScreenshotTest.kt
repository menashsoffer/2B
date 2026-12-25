package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.ChargeDraft
import com.menash.myself.feature.money.ChargeEditor
import com.menash.myself.feature.money.ChargingUi
import com.menash.myself.feature.money.MoneySamples
import com.menash.myself.feature.money.domain.chargeYears
import com.menash.myself.feature.money.recentPlaces
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.captureR2Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** "טעינות" goldens at font 1.0 and 1.3: a filled year, the first visit, and the sheet. The app is always dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class ChargingScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 10, 30)
    private val years = chargeYears(MoneySamples.charges)
    private val filled = ChargingUi(open = true, ready = true, years = years, shown = years.first(), places = recentPlaces(MoneySamples.charges))
    private val editor = ChargeEditor(
        ChargeDraft(id = "charge-1", year = 2026, date = LocalDate.of(2026, 10, 12), order = 2, price = "1.05", kwh = "40", parking = "12", place = "חניון לדוגמה"),
        isNew = false,
    )

    @Test fun charging_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) { ChargingContent(filled, ChargingActions()) }
    @Test fun charging_font13() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.3f) { ChargingContent(filled, ChargingActions()) }
    @Test fun chargingEmpty_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) {
        ChargingContent(ChargingUi(open = true, ready = true), ChargingActions())
    }
    @Test fun chargingForm_font10() = form(1.0f)
    @Test fun chargingForm_font13() = form(1.3f)

    private fun form(font: Float) = composeRule.captureR2Screen(darkTheme = false, fontScale = font) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) {
            ChargeForm(editor, filled.places, today, onChange = {}, onPickDate = {}, onSave = {}, onDelete = {})
        }
    }

    @Test
    fun aTap_adds_andTouchingTheLiquidDoesNotBreakIt() {
        var added = 0
        val lastYear = filled.copy(shown = years.last())
        composeRule.setContent {
            MyApplicationTheme { ChargingContent(lastYear, ChargingActions(onAdd = { added++ })) }
        }
        composeRule.onNodeWithTag("charging_vessel").performTouchInput { down(center); moveBy(androidx.compose.ui.geometry.Offset(30f, 0f)); up() }
        composeRule.onNodeWithTag("charging_add").performClick()
        assertEquals(1, added)
    }

    @Test
    fun theLiquid_isTheElectricityPartOfTheCost() {
        // 42.13 + 10.00 of energy and 12.00 of parking.
        assertEquals(81, energyPercent(years.first()))
        assertEquals(100, energyPercent(years.last()))
        val free = chargeYears(MoneySamples.charges.filter { it.total.isZero() })
        assertNull(energyPercent(free.single()))
    }
}
