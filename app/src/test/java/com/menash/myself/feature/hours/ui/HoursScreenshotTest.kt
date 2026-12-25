package com.menash.myself.feature.hours.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.hours.ClaudeUpdate
import com.menash.myself.feature.hours.DayEditor
import com.menash.myself.feature.hours.HoursUi
import com.menash.myself.feature.hours.SettingsEditor
import com.menash.myself.feature.hours.settingsDraftOf
import com.menash.myself.feature.hours.data.HoursSource
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.dayDraftOf
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursCalculator
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.captureR2Screen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** "שעות" goldens at font 1.0 and 1.3. Every report here is made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class HoursScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val calculator = HoursCalculator(HoursSettings())
    private fun work(day: Int, end: Int) =
        WorkDay(LocalDate.of(2026, 12, day), DayType.WORK, listOf(Punch(LocalTime.of(7, 30), LocalTime.of(end, 0))))
    private val reports = listOf(
        work(1, 16), work(2, 15), work(3, 17), WorkDay(LocalDate.of(2026, 12, 6), DayType.VACATION), work(7, 14),
        work(8, 18), work(10, 16), work(13, 15), work(14, 16), work(15, 17), WorkDay(today, DayType.WORK, listOf(Punch(LocalTime.of(7, 45)))),
    ).associateBy { it.date }
    private val claude = HoursUpdate("c1", LocalDate.of(2026, 12, 15), HoursSource.CLAUDE, 1, null, work(15, 17))
    private val filled = HoursUi(
        ready = true, today = today, month = calculator.month(YearMonth.of(2026, 12), reports, today), quotaMinutes = 2_400,
        atWorkSince = LocalTime.of(7, 45), claude = listOf(ClaudeUpdate(claude, true)),
    )

    @Test fun hours_font10() = screen(1.0f, filled)
    @Test fun hours_font13() = screen(1.3f, filled)
    @Test fun hoursEstimate_font10() = screen(1.0f, HoursUi(ready = true, today = today, month = calculator.month(YearMonth.of(2027, 4), emptyMap(), today)))
    @Test fun hoursSignedOut_font10() = screen(1.0f, HoursUi(signedIn = false, today = today))
    @Test fun hoursSettings_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) {
        val month = YearMonth.of(2026, 12)
        Box(Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) {
            SettingsForm(SettingsEditor(month, settingsDraftOf(HoursSettings(), month)), onChange = {}, onSave = {})
        }
    }
    @Test fun hoursForm_font10() = form(1.0f)
    @Test fun hoursForm_font13() = form(1.3f)

    private fun screen(font: Float, ui: HoursUi) = composeRule.captureR2Screen(darkTheme = false, fontScale = font) { HoursContent(ui, HoursActions()) }

    private fun form(font: Float) = composeRule.captureR2Screen(darkTheme = false, fontScale = font) {
        val day = work(15, 17)
        Box(Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) {
            DayForm(DayEditor(dayDraftOf(day.date, day), day), onChange = {}, onSave = {}, onDelete = {})
        }
    }

    @Test
    fun theButtons_reachTheirActions() {
        var clocked = 0
        var moved = 0L
        composeRule.setContent { MyApplicationTheme { HoursContent(filled, HoursActions(onClock = { clocked++ }, onMonth = { moved += it })) } }
        composeRule.onNodeWithTag("hours_clock").performClick()
        composeRule.onNodeWithTag("hours_previous").performClick()
        assertEquals(1, clocked)
        assertEquals(-1L, moved)
    }
}
