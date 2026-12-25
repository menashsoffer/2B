package com.menash.myself.feature.learning.domain

import java.time.LocalDate

/** Where a video came from, so the bots that send videos can be judged by what was learned from them. */
enum class LessonSource { INSTINCT, CLAUDE, SELF }

/**
 * One learning video. An empty [note] means "watched" on a busy day; a filled one is the one thing learned,
 * written from memory. [videoId] is null for a link that is not YouTube.
 */
data class Lesson(
    val id: String,
    val url: String,
    val videoId: String?,
    val title: String,
    val watchedOn: LocalDate,
    val topic: String,
    val note: String,
    val source: LessonSource,
    val createdAt: Long,
) {
    val watchedOnly: Boolean get() = note.isBlank()
}

/** The daily goal, the minimum that still counts as a learning day, and the "if, then" plan. */
data class LearningSettings(
    val dailyGoal: Int = DEFAULT_GOAL,
    val dailyMinimum: Int = DEFAULT_MINIMUM,
    val ifThen: String = "",
) {
    companion object {
        const val DEFAULT_GOAL = 2
        const val DEFAULT_MINIMUM = 1
        const val MAX_PER_DAY = 20
    }
}
