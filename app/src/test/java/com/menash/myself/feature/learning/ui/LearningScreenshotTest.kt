package com.menash.myself.feature.learning.ui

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
import com.menash.myself.feature.learning.LearningSettingsEditor
import com.menash.myself.feature.learning.LearningUi
import com.menash.myself.feature.learning.LessonEditor
import com.menash.myself.feature.learning.draftOf
import com.menash.myself.feature.learning.domain.LearningProgress
import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.learning.settingsDraftOf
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

/** "למידה" goldens at font 1.0 and 1.3. Every video here is made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class LearningScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 25)
    private val settings = LearningSettings(2, 1, "אחרי הקפה בבוקר")
    private fun video(id: String, back: Long, title: String, topic: String, note: String, source: LessonSource) =
        Lesson(id, "https://www.youtube.com/watch?v=abcdefghij$id", "abcdefghij$id", title, today.minusDays(back), topic, note, source, back)
    private val lessons = listOf(
        video("a", 0, "איך בונים סוכן AI", "AI", "לתת לסוכן כלי אחד בכל פעם", LessonSource.INSTINCT),
        video("b", 1, "ניהול זמן לאנשים עמוסים", "ניהול", "", LessonSource.CLAUDE),
        video("c", 2, "Prompt chaining", "AI", "לפרק משימה לשלבים", LessonSource.SELF),
        video("d", 4, "הקשבה פעילה", "תקשורת", "לחזור במילים שלי על מה ששמעתי", LessonSource.INSTINCT),
    ) + (5L..20L step 2).map { video("x$it", it, "סרטון $it", "AI", "", LessonSource.SELF) }
    private val filled = LearningUi(
        ready = true, today = today,
        progress = LearningProgress.day(lessons, today, settings),
        learningDays = LearningProgress.learningDays(lessons, today, settings),
        window = LearningProgress.window(lessons, today),
        ifThen = settings.ifThen,
        todayLessons = lessons.filter { it.watchedOn == today },
        topics = LearningProgress.topics(lessons),
        results = LearningProgress.search(lessons, "").take(4),
        total = lessons.size,
    )

    @Test fun learning_font10() = screen(1.0f, filled)
    @Test fun learning_font13() = screen(1.3f, filled)
    @Test fun learningEmpty_font10() = screen(1.0f, LearningUi(ready = true, today = today, progress = LearningProgress.day(emptyList(), today, LearningSettings()), window = List(30) { 0 }))
    @Test fun learningSignedOut_font10() = screen(1.0f, LearningUi(signedIn = false, today = today))
    @Test fun learningForm_font10() = form(1.0f)
    @Test fun learningForm_font13() = form(1.3f)
    @Test fun learningSettings_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) {
            LearningSettingsForm(LearningSettingsEditor(settingsDraftOf(settings)), onChange = {}, onSave = {})
        }
    }

    private fun screen(font: Float, ui: LearningUi) =
        composeRule.captureR2Screen(darkTheme = false, fontScale = font) { LearningContent(ui, LearningActions()) }

    private fun form(font: Float) = composeRule.captureR2Screen(darkTheme = false, fontScale = font) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) {
            LessonForm(LessonEditor(draftOf(lessons.first()), existing = true), listOf("AI", "ניהול", "תקשורת"), today, LessonFormActions())
        }
    }

    @Test
    fun theButtons_reachTheirActions() {
        var added = 0
        var settingsOpened = 0
        composeRule.setContent {
            MyApplicationTheme { LearningContent(filled, LearningActions(onAdd = { added++ }, onSettings = { settingsOpened++ })) }
        }
        composeRule.onNodeWithTag("learning_add").performClick()
        composeRule.onNodeWithTag("learning_if_then").performClick()
        assertEquals(1, added)
        assertEquals(1, settingsOpened)
    }
}
