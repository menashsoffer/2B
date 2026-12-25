package com.menash.myself.feature.learning

import com.menash.myself.feature.learning.data.LearningDocuments
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.learning.domain.SharedLink
import com.menash.myself.feature.learning.domain.YouTubeLink
import java.time.LocalDate

/** What the video sheet edits. [id] is fixed when the sheet opens, so a retried save never makes a second video. */
data class LessonDraft(
    val id: String,
    val url: String = "",
    val title: String = "",
    val topic: String = "",
    val note: String = "",
    val source: LessonSource = LessonSource.SELF,
    val watchedOn: LocalDate,
    val createdAt: Long,
)

enum class LessonError { NO_LINK, TOO_LONG, FUTURE }

sealed interface LessonResult {
    data class Valid(val lesson: Lesson) : LessonResult
    data class Invalid(val error: LessonError) : LessonResult
}

fun draftOf(lesson: Lesson): LessonDraft = LessonDraft(
    id = lesson.id, url = lesson.url, title = lesson.title, topic = lesson.topic, note = lesson.note,
    source = lesson.source, watchedOn = lesson.watchedOn, createdAt = lesson.createdAt,
)

fun draftOf(id: String, shared: SharedLink?, today: LocalDate, createdAt: Long): LessonDraft = LessonDraft(
    id = id,
    url = shared?.let(YouTubeLink::canonical).orEmpty(),
    title = shared?.title.orEmpty(),
    watchedOn = today,
    createdAt = createdAt,
)

fun buildLesson(draft: LessonDraft, today: LocalDate): LessonResult {
    val typed = draft.url.trim()
    val withScheme = if (typed.isEmpty() || typed.startsWith("http://") || typed.startsWith("https://")) typed else "https://$typed"
    val link = YouTubeLink.parse(withScheme) ?: return LessonResult.Invalid(LessonError.NO_LINK)
    if (draft.watchedOn.isAfter(today)) return LessonResult.Invalid(LessonError.FUTURE)
    val title = draft.title.trim()
    val topic = draft.topic.trim()
    val note = draft.note.trim()
    val url = YouTubeLink.canonical(link)
    if (url.length > LearningDocuments.MAX_URL || listOf(title, topic, note).any { it.length > LearningDocuments.MAX_TEXT }) {
        return LessonResult.Invalid(LessonError.TOO_LONG)
    }
    return LessonResult.Valid(
        Lesson(
            id = draft.id, url = url, videoId = link.videoId, title = title, watchedOn = draft.watchedOn,
            topic = topic, note = note, source = draft.source, createdAt = draft.createdAt,
        ),
    )
}
