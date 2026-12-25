package com.menash.myself.feature.learning.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

internal fun lesson(
    id: String,
    on: LocalDate,
    topic: String = "",
    note: String = "",
    title: String = "סרטון $id",
    videoId: String? = "vid$id",
    at: Long = 0,
) = Lesson(id, "https://www.youtube.com/watch?v=$videoId", videoId, title, on, topic, note, LessonSource.SELF, at)

class LearningProgressTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val settings = LearningSettings(dailyGoal = 2, dailyMinimum = 1)

    @Test
    fun oneVideoMeetsTheMinimum_twoReachTheGoal() {
        val one = LearningProgress.day(listOf(lesson("a", today)), today, settings)
        assertTrue(one.met)
        assertFalse(one.reachedGoal)
        assertEquals(0.5f, one.level)
        val two = LearningProgress.day(listOf(lesson("a", today), lesson("b", today), lesson("c", today)), today, settings)
        assertTrue(two.reachedGoal)
        assertEquals(1f, two.level)
        assertFalse(LearningProgress.day(emptyList(), today, settings).met)
    }

    @Test
    fun learningDaysCountOnlyTheLast30DaysThatReachedTheMinimum() {
        val lessons = listOf(
            lesson("a", today), lesson("b", today),
            lesson("c", today.minusDays(29)),
            lesson("d", today.minusDays(30)),
            lesson("e", today.minusDays(3)),
        )
        assertEquals(3, LearningProgress.learningDays(lessons, today, settings))
        assertEquals(1, LearningProgress.learningDays(lessons, today, settings.copy(dailyMinimum = 2)))
    }

    @Test
    fun aMissedDayNeverResetsAnything() {
        val lessons = (1..10L).filter { it != 5L }.map { lesson("x$it", today.minusDays(it)) }
        assertEquals(9, LearningProgress.learningDays(lessons, today, settings))
    }

    @Test
    fun windowIsOldestFirstAndEndsToday() {
        val window = LearningProgress.window(listOf(lesson("a", today), lesson("b", today), lesson("c", today.minusDays(29))), today)
        assertEquals(30, window.size)
        assertEquals(1, window.first())
        assertEquals(2, window.last())
    }

    @Test
    fun topicsBiggestFirst_blankLeftOut() {
        val lessons = listOf(lesson("a", today, "AI"), lesson("b", today, "AI "), lesson("c", today, "ניהול"), lesson("d", today, " "))
        assertEquals(listOf(TopicCount("AI", 2), TopicCount("ניהול", 1)), LearningProgress.topics(lessons))
    }

    @Test
    fun searchMatchesEveryWordInTitleTopicOrNote_newestFirst() {
        val lessons = listOf(
            lesson("a", today.minusDays(2), topic = "AI", note = "Prompt chaining עובד"),
            lesson("b", today, topic = "AI", title = "Agents"),
            lesson("c", today.minusDays(1), topic = "ניהול", note = "פגישות קצרות"),
        )
        assertEquals(listOf("b", "c", "a"), LearningProgress.search(lessons, "").map { it.id })
        assertEquals(listOf("a"), LearningProgress.search(lessons, "prompt עובד").map { it.id })
        assertEquals(listOf("b", "a"), LearningProgress.search(lessons, "", topic = "AI").map { it.id })
        assertEquals(emptyList<String>(), LearningProgress.search(lessons, "פגישות", topic = "AI").map { it.id })
    }

    @Test
    fun sameVideoSameDayIsFound_butNotItself() {
        val saved = lesson("a", today, videoId = "abcdefghijk")
        val lessons = listOf(saved)
        assertNotNull(LearningProgress.sameVideoSameDay(lessons, "x", "abcdefghijk", today))
        assertNull(LearningProgress.sameVideoSameDay(lessons, "x", "abcdefghijk", today, exceptId = "a"))
        assertNull(LearningProgress.sameVideoSameDay(lessons, "x", "abcdefghijk", today.minusDays(1)))
    }
}
