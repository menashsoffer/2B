package com.menash.myself.feature.learning.domain

import java.time.LocalDate

/** Today against the goal. [met] = at least the minimum, which already counts as a learning day. */
data class DayProgress(val date: LocalDate, val count: Int, val goal: Int, val minimum: Int) {
    val met: Boolean get() = count >= minimum
    val reachedGoal: Boolean get() = count >= goal
    val level: Float get() = if (goal <= 0) 0f else (count.toFloat() / goal).coerceIn(0f, 1f)
}

/** A topic and how many videos it holds; the library lists the biggest first. */
data class TopicCount(val topic: String, val count: Int)

/**
 * The learning engine. No streak that falls to zero: a missed day after a long run makes people quit
 * (Silverman & Barasch 2023), so progress is "learning days in the last [WINDOW_DAYS]".
 */
object LearningProgress {
    const val WINDOW_DAYS = 30

    fun day(lessons: List<Lesson>, date: LocalDate, settings: LearningSettings): DayProgress =
        DayProgress(date, lessons.count { it.watchedOn == date }, settings.dailyGoal, settings.dailyMinimum)

    /** Days in the [WINDOW_DAYS] ending on [today] (today included) that reached the minimum. */
    fun learningDays(lessons: List<Lesson>, today: LocalDate, settings: LearningSettings): Int {
        val from = today.minusDays(WINDOW_DAYS - 1L)
        return lessons.asSequence()
            .filter { it.watchedOn in from..today }
            .groupingBy { it.watchedOn }.eachCount()
            .count { (_, count) -> count >= settings.dailyMinimum.coerceAtLeast(1) }
    }

    /** Videos per day over the window, oldest first, for the small bars on the screen and the widget. */
    fun window(lessons: List<Lesson>, today: LocalDate, days: Int = WINDOW_DAYS): List<Int> {
        val counts = lessons.groupingBy { it.watchedOn }.eachCount()
        return (days - 1 downTo 0).map { back -> counts[today.minusDays(back.toLong())] ?: 0 }
    }

    fun topics(lessons: List<Lesson>): List<TopicCount> =
        lessons.mapNotNull { it.topic.trim().takeIf(String::isNotEmpty) }
            .groupingBy { it }.eachCount()
            .map { (topic, count) -> TopicCount(topic, count) }
            .sortedWith(compareByDescending<TopicCount> { it.count }.thenBy { it.topic })

    /** Newest first. The query matches title, topic and note, ignoring case; a blank query matches all. */
    fun search(lessons: List<Lesson>, query: String, topic: String? = null): List<Lesson> {
        val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return lessons.asSequence()
            .filter { topic == null || it.topic.trim() == topic }
            .filter { lesson ->
                val text = "${lesson.title} ${lesson.topic} ${lesson.note}".lowercase()
                words.all { it in text }
            }
            .sortedWith(compareByDescending<Lesson> { it.watchedOn }.thenByDescending { it.createdAt })
            .toList()
    }

    /** The same video already saved that day; saving again is allowed, but the person is told first. */
    fun sameVideoSameDay(lessons: List<Lesson>, url: String, videoId: String?, date: LocalDate, exceptId: String? = null): Lesson? =
        lessons.firstOrNull { lesson ->
            lesson.id != exceptId && lesson.watchedOn == date &&
                (if (videoId != null) lesson.videoId == videoId else lesson.url == url)
        }
}
