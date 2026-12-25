package com.menash.myself.feature.hours.domain

import java.time.DayOfWeek
import java.time.LocalDate

/** The credited minutes of one Sunday-to-Saturday week, inside its month. */
data class WeekHours(val from: LocalDate, val to: LocalDate, val credited: Double)

/** The month by weeks, oldest first. Weeks with nothing reported are left out. */
fun hoursByWeek(month: MonthHours): List<WeekHours> =
    month.days.groupBy { day -> day.date.minusDays((day.date.dayOfWeek.value % DayOfWeek.entries.size).toLong()) }
        .toSortedMap()
        .map { (_, days) ->
            val work = days.filter { it.date.dayOfWeek !in setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY) || it.credit != null }
            WeekHours((work.firstOrNull() ?: days.first()).date, (work.lastOrNull() ?: days.last()).date, days.sumOf { it.credit ?: 0.0 })
        }
        .filter { it.credited > 0 }

/** One place in the calendar grid: a day, or null before the first and after the last. */
fun calendarRows(month: MonthHours): List<List<DayHours?>> {
    val reportedWeekend = month.days.filter { it.date.dayOfWeek in setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY) && it.report != null }
        .maxOfOrNull { it.date.dayOfWeek.value % 7 }
    val columns = (reportedWeekend ?: 4) + 1
    return month.days.groupBy { day -> day.date.minusDays((day.date.dayOfWeek.value % 7).toLong()) }.toSortedMap()
        .map { (sunday, days) -> (0 until columns).map { offset -> days.firstOrNull { it.date == sunday.plusDays(offset.toLong()) } } }
        .filter { row -> row.any { it != null } }
}

/** How far the month should have been by today, as a share of its target; null without a target. */
fun paceShare(month: MonthHours): Float? =
    if (month.target > 0) ((month.credited - month.balance) / month.target).toFloat().coerceIn(0f, 1f) else null
