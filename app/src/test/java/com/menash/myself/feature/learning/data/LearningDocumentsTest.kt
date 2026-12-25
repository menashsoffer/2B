package com.menash.myself.feature.learning.data

import com.menash.myself.feature.learning.domain.LearningSettings
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class LearningDocumentsTest {
    private val lesson = Lesson(
        "l1", "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "dQw4w9WgXcQ", "כותרת", LocalDate.of(2026, 12, 25),
        "AI", "דבר אחד", LessonSource.INSTINCT, 1_766_650_000_000,
    )

    @Test
    fun lessonRoundTrips() {
        val doc = LearningDocuments.encode(lesson)
        assertEquals(1L, doc["v"])
        assertEquals("INSTINCT", doc["source"])
        assertEquals(lesson, LearningDocuments.lesson("l1", doc))
    }

    @Test
    fun aWatchedOnlyVideoWithoutYouTubeIdRoundTrips() {
        val plain = lesson.copy(videoId = null, url = "https://example.com/x", note = "", title = "")
        val doc = LearningDocuments.encode(plain)
        assertEquals(false, doc.containsKey("videoId"))
        assertEquals(plain, LearningDocuments.lesson("l1", doc))
    }

    @Test
    fun settingsRoundTrip() {
        val settings = LearningSettings(3, 1, "אחרי הקפה")
        assertEquals(settings, LearningDocuments.settings(LearningDocuments.encode(settings)))
    }

    @Test
    fun brokenDocumentsAreRefused_neverFilledIn() {
        val good = LearningDocuments.encode(lesson)
        listOf(
            good - "url",
            good + ("url" to ""),
            good + ("source" to "BOT"),
            good + ("watchedOn" to "25/12"),
            good + ("v" to 2L),
            good - "createdAt",
        ).forEach { bad -> assertThrows(IllegalArgumentException::class.java) { LearningDocuments.lesson("l1", bad) } }
        val settings = LearningDocuments.encode(LearningSettings())
        listOf(settings + ("dailyGoal" to 0L), settings + ("dailyMinimum" to 3L), settings - "dailyGoal").forEach { bad ->
            assertThrows(IllegalArgumentException::class.java) { LearningDocuments.settings(bad) }
        }
    }
}
