package com.menash.myself.feature.update.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.update.Changes
import com.menash.myself.feature.update.UpdatePlan
import com.menash.myself.feature.update.UpdateUi
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.captureR2Screen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.time.LocalDate

/** The yes sheet for an update file. Every number here is made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class UpdateScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val plan = UpdatePlan(
        charges = Changes((1L..12L).map { CarCharge("c$it", 2026, null, it, BigDecimal("1.02"), BigDecimal("30"), Money(500)) }, replaced = 2),
        days = Changes((1..6).map { WorkDay(LocalDate.of(2026, 12, it), DayType.WORK) }, replaced = 1),
        settings = HoursSettings(),
    )

    @Test fun update_font10() = sheet(1.0f, UpdateUi(plan = plan))
    @Test fun update_font13() = sheet(1.3f, UpdateUi(plan = plan))
    @Test fun updateUnreadable_font10() = sheet(1.0f, UpdateUi(unreadable = true))

    private fun sheet(font: Float, ui: UpdateUi) = composeRule.captureR2Screen(darkTheme = false, fontScale = font) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) { UpdateContent(ui, {}, {}) }
    }

    @Test fun policiesAreCounted() {
        val policies = (1..3).map {
            InsurancePolicy("p$it", InsuranceKind.HEALTH, "חברה לדוגמה", "", listOf("דנה"), Money(100), emptySet(), null, LocalDate.of(2026, 12, 25))
        }
        composeRule.setContent {
            MyApplicationTheme { UpdateContent(UpdateUi(plan = UpdatePlan(policies = Changes(policies, replaced = 1))), {}, {}) }
        }
        composeRule.onNodeWithText("פוליסות ביטוח").assertExists()
        composeRule.onNodeWithText("חדשות: 2 · יוחלפו: 1").assertExists()
    }

    @Test fun buttonsAnswer() {
        var applied = 0
        var dismissed = 0
        composeRule.setContent { MyApplicationTheme { UpdateContent(UpdateUi(plan = plan), { applied++ }, { dismissed++ }) } }
        composeRule.onNodeWithTag("update_apply").performClick()
        composeRule.onNodeWithTag("update_close").performClick()
        assertEquals(1 to 1, applied to dismissed)
    }
}
