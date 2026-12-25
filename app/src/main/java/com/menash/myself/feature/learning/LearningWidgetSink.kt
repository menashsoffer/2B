package com.menash.myself.feature.learning

import com.menash.myself.feature.learning.data.LearningData
import com.menash.myself.feature.learning.domain.LearningProgress
import java.time.LocalDate

/**
 * What the home screen widget shows, kept on the phone so the widget never waits for the network.
 * [counts] are videos per day over the last window, by date, so the widget can roll over at midnight by itself.
 */
data class WidgetSnapshot(
    val goal: Int,
    val minimum: Int,
    val ifThen: String,
    val counts: Map<LocalDate, Int>,
) {
    fun today(date: LocalDate): Int = counts[date] ?: 0

    fun learningDays(date: LocalDate): Int {
        val from = date.minusDays(LearningProgress.WINDOW_DAYS - 1L)
        return counts.count { (day, count) -> day in from..date && count >= minimum.coerceAtLeast(1) }
    }

    companion object {
        fun of(data: LearningData, today: LocalDate): WidgetSnapshot {
            val from = today.minusDays(LearningProgress.WINDOW_DAYS.toLong())
            return WidgetSnapshot(
                goal = data.settings.dailyGoal,
                minimum = data.settings.dailyMinimum,
                ifThen = data.settings.ifThen,
                counts = data.lessons.filter { !it.watchedOn.isBefore(from) }.groupingBy { it.watchedOn }.eachCount(),
            )
        }
    }
}

/** Receives every new state of the videos. The app writes it for the widget; tests ignore it. */
fun interface LearningWidgetSink {
    fun publish(snapshot: WidgetSnapshot)
}
