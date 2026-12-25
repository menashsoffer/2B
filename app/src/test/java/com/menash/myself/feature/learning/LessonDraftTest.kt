package com.menash.myself.feature.learning

import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.learning.domain.YouTubeLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LessonDraftTest {
    private val today = LocalDate.of(2026, 12, 25)

    @Test
    fun aSharedLinkBecomesACleanLesson() {
        val draft = draftOf("id1", YouTubeLink.parse("https://youtu.be/dQw4w9WgXcQ?si=track"), today, 5)
        val result = buildLesson(draft.copy(topic = " AI ", note = " ", source = LessonSource.CLAUDE), today) as LessonResult.Valid
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", result.lesson.url)
        assertEquals("dQw4w9WgXcQ", result.lesson.videoId)
        assertEquals("AI", result.lesson.topic)
        assertEquals("", result.lesson.note)
        assertEquals(LessonSource.CLAUDE, result.lesson.source)
        assertEquals(5L, result.lesson.createdAt)
    }

    @Test
    fun aLinkTypedWithoutHttpsIsAccepted() {
        val draft = LessonDraft("id", url = "youtu.be/dQw4w9WgXcQ", watchedOn = today, createdAt = 0)
        assertEquals("dQw4w9WgXcQ", (buildLesson(draft, today) as LessonResult.Valid).lesson.videoId)
    }

    @Test
    fun refusals() {
        val draft = LessonDraft("id", url = "https://youtu.be/dQw4w9WgXcQ", watchedOn = today, createdAt = 0)
        assertEquals(LessonResult.Invalid(LessonError.NO_LINK), buildLesson(draft.copy(url = " "), today))
        assertEquals(LessonResult.Invalid(LessonError.FUTURE), buildLesson(draft.copy(watchedOn = today.plusDays(1)), today))
        assertEquals(LessonResult.Invalid(LessonError.TOO_LONG), buildLesson(draft.copy(note = "x".repeat(2_001)), today))
    }

    @Test
    fun settingsNeedWholeNumbersAndAMinimumNotAboveTheGoal() {
        assertEquals(2, buildSettings(LearningSettingsDraft("2", "1", " אחרי הקפה "))?.dailyGoal)
        assertEquals("אחרי הקפה", buildSettings(LearningSettingsDraft("2", "1", " אחרי הקפה "))?.ifThen)
        assertNull(buildSettings(LearningSettingsDraft("2", "3", "")))
        assertNull(buildSettings(LearningSettingsDraft("0", "0", "")))
        assertNull(buildSettings(LearningSettingsDraft("2.5", "1", "")))
        assertNull(buildSettings(LearningSettingsDraft("21", "1", "")))
    }
}
