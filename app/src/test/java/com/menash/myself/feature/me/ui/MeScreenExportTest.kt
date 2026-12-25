package com.menash.myself.feature.me.ui

import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.menash.myself.core.auth.AuthSession
import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.export.ExportViewModel
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.data.HoursRepository
import com.menash.myself.feature.hours.data.HoursUpdate
import com.menash.myself.feature.hours.data.UndoPlan
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.learning.data.LearningData
import com.menash.myself.feature.learning.data.LearningRepository
import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.money.FakeMoneyRepository
import com.menash.myself.feature.money.FakeTransactionRepository
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.domain.Donation
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MeScreenExportTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun readyExport_shareStartsOnce_whenWriterSuspendsAcrossAFrame() {
        val shares = AtomicInteger(0)
        val today = LocalDate.of(2026, 12, 25)
        val vm = ExportViewModel(
            money = FakeMoneyRepository(
                MoneyData(
                    householdReady = true,
                    donations = listOf(Donation("don-dana", today, Money(180_00), "עמותת דמו")),
                ),
            ),
            transactions = FakeTransactionRepository(),
            hours = readyHours(),
            learning = readyLearning(),
            today = { today },
            errorReporter = DefaultErrorReporter(),
        )
        composeRule.setContent {
            MyApplicationTheme {
                MeScreen(
                    session = AuthSession("dana", "דנה", "dana@example.com"),
                    onRequestSignIn = {},
                    onSignedOut = {},
                    onOpenHousehold = {},
                    dialogsInWindow = false,
                    exportViewModel = vm,
                    writeExport = { _, _ ->
                        withFrameNanos { }
                        withFrameNanos { }
                        true
                    },
                    openShare = {
                        shares.incrementAndGet()
                        true
                    },
                )
            }
        }
        composeRule.onNodeWithTag("me_export").performScrollTo()
        composeRule.onNodeWithTag("me_export").assertIsDisplayed()
        composeRule.onNodeWithTag("me_export").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            shares.get() == 1
        }
        assertEquals(1, shares.get())
    }

    private fun readyHours() = object : HoursRepository {
        override fun observe() = MutableStateFlow(HoursData(ready = true))
        override suspend fun write(update: HoursUpdate) = Unit
        override suspend fun saveSettings(settings: HoursSettings) = Unit
        override suspend fun undo(plan: UndoPlan.Restore) = Unit
    }

    private fun readyLearning() = object : LearningRepository {
        override fun observe() = MutableStateFlow(LearningData(ready = true))
        override suspend fun save(lesson: Lesson) = Unit
        override suspend fun delete(id: String) = Unit
        override suspend fun saveSettings(settings: LearningSettings) = Unit
    }
}
