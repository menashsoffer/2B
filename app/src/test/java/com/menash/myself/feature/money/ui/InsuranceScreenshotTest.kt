package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.InsuranceDraft
import com.menash.myself.feature.money.InsuranceEditor
import com.menash.myself.feature.money.InsuranceField
import com.menash.myself.feature.money.InsuranceUi
import com.menash.myself.feature.money.insuranceView
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.testing.DarkQualifiers
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.captureR2Screen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * "ביטוחים" goldens: four sample policies (made-up names and amounts) with an overlap in surgery cover,
 * a renewal within 60 days and a stale policy; the empty screen; and the policy sheet new and with an error.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class InsuranceScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val policies = listOf(
        InsurancePolicy(
            "h1", InsuranceKind.SUPPLEMENTARY, "קופה א", "מושלם", listOf("דנה", "יואב"), Money(9_800),
            setOf(Coverage.SURGERY_ISRAEL, Coverage.SPECIALISTS, Coverage.TESTS), null, LocalDate.of(2026, 11, 1),
        ),
        InsurancePolicy(
            "h2", InsuranceKind.HEALTH, "חברה ב", "בריאות פרטי", listOf("דנה"), Money(14_250),
            setOf(Coverage.SURGERY_ISRAEL, Coverage.DRUGS_OUTSIDE_BASKET, Coverage.TRANSPLANTS), LocalDate.of(2027, 1, 15), LocalDate.of(2026, 8, 3),
        ),
        InsurancePolicy(
            "l1", InsuranceKind.LIFE, "חברה ג", "ריסק", listOf("יואב"), Money(6_400),
            setOf(Coverage.DEATH), null, LocalDate.of(2025, 6, 1),
        ),
        InsurancePolicy(
            "c1", InsuranceKind.CAR_COMPREHENSIVE, "חברה ד", "", listOf("יואב"), Money(31_000),
            setOf(Coverage.CAR_DAMAGE, Coverage.CAR_THIRD_PARTY), LocalDate.of(2027, 7, 1), LocalDate.of(2026, 7, 1),
        ),
    )
    private val full = InsuranceUi(true, insuranceView(policies, today))

    @Test fun insurancePolicies_light_font10() = screen(full, dark = false, font = 1.0f)
    @Test fun insurancePolicies_light_font13() = screen(full, dark = false, font = 1.3f)
    @Test @Config(sdk = [36], qualifiers = DarkQualifiers)
    fun insurancePolicies_dark_font10() = screen(full, dark = true, font = 1.0f)

    @Test fun insuranceEmpty_light_font10() = screen(InsuranceUi(true, insuranceView(emptyList(), today)), dark = false, font = 1.0f)

    @Test fun insuranceFormNew_light_font10() = sheet(dark = false, font = 1.0f) {
        InsuranceForm(InsuranceEditor(InsuranceDraft(insurer = "חברה ב", coverages = setOf(Coverage.SURGERY_ISRAEL)), isNew = true), {}, {}, {})
    }

    @Test @Config(sdk = [36], qualifiers = DarkQualifiers)
    fun insuranceFormError_dark_font13() = sheet(dark = true, font = 1.3f) {
        val draft = InsuranceDraft(id = "l1", kind = InsuranceKind.LIFE, insurer = "חברה ג", insured = "יואב", premium = "abc", yearly = true)
        InsuranceForm(InsuranceEditor(draft, isNew = false, invalid = InsuranceField.PREMIUM), {}, {}, {})
    }

    private fun screen(ui: InsuranceUi, dark: Boolean, font: Float) {
        composeRule.captureR2Screen(darkTheme = dark, fontScale = font) {
            Rtl { InsuranceContent(ui = ui, actions = InsuranceActions()) }
        }
    }

    private fun sheet(dark: Boolean, font: Float, content: @Composable () -> Unit) {
        composeRule.captureR2Screen(darkTheme = dark, fontScale = font) {
            Rtl { Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) { content() } }
        }
    }
}

@Composable
private fun Rtl(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
}
