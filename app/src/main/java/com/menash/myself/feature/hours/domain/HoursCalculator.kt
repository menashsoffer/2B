package com.menash.myself.feature.hours.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** One day of the month as the screen shows it. Minutes are not rounded; only the display rounds. */
data class DayHours(
    val date: LocalDate,
    val report: WorkDay?,
    val calendar: CalendarDay?,
    val target: Double,
    /** Null when nothing countable was reported. */
    val credit: Double?,
)

data class MonthHours(
    val month: YearMonth,
    val days: List<DayHours>,
    val target: Double,
    val credited: Double,
    /** Up to today; today counts only once it has a credit. */
    val balance: Double,
    val overtime: Double,
    val shortfall: Double,
    /** Past days that had a target and no report. */
    val unreported: List<LocalDate>,
    /** From today on, days with a target and no report yet. */
    val daysLeft: Int,
    /** False when the special days of the year are an estimate. */
    val verified: Boolean,
) {
    /** What is still missing to the month's target; negative is a surplus. */
    val missing: Double get() = target - credited

    /** Per remaining day. Null when no day is left; never negative. */
    val neededPerDay: Double? get() = if (daysLeft == 0) null else missing.coerceAtLeast(0.0) / daysLeft
}

/** The rules of the attendance site, moved as they were. Work days are Sunday to Thursday. */
class HoursCalculator(
    private val settings: HoursSettings,
    private val calendar: WorkCalendar = WorkCalendar.Municipality,
) {
    fun month(month: YearMonth, reports: Map<LocalDate, WorkDay>, today: LocalDate): MonthHours {
        val dates = (1..month.lengthOfMonth()).map(month::atDay)
        val factor = factor(month, dates)
        val days = dates.map { date ->
            val report = reports[date]
            val target = when {
                date < settings.start -> 0.0
                report?.requiredMinutes != null -> report.requiredMinutes.toDouble()
                else -> baseTarget(date) * factor
            }
            DayHours(date, report, calendar[date], target, report?.let { credit(it, target) })
        }
        val counted = days.filter { it.date < today || (it.date == today && it.credit != null) }
        return MonthHours(
            month = month,
            days = days,
            target = days.sumOf { it.target },
            credited = days.sumOf { it.credit ?: 0.0 },
            balance = counted.sumOf { (it.credit ?: 0.0) - it.target },
            overtime = days.filter { it.report?.type == DayType.WORK }.sumOf { ((it.credit ?: 0.0) - it.target).coerceAtLeast(0.0) },
            shortfall = counted.sumOf { (it.target - (it.credit ?: 0.0)).coerceAtLeast(0.0) },
            unreported = counted.filter { it.credit == null && it.target > 0 }.map { it.date },
            daysLeft = days.count { it.date >= today && it.credit == null && it.target > 0 },
            verified = calendar.isVerified(month.year),
        )
    }

    /** Closed punches inside the window, less the break. With none closed, the typed total; with neither, null. */
    fun worked(report: WorkDay): Double? {
        val closed = report.punches.filter { it.end != null }
        if (closed.isEmpty()) return report.manualMinutes?.toDouble()
        val inWindow = closed.sumOf { punch ->
            val from = maxOf(punch.start, settings.windowStart)
            val to = minOf(punch.end ?: punch.start, settings.windowEnd)
            (to.minutes() - from.minutes()).coerceAtLeast(0)
        }
        return (inWindow - settings.breakMinutes).coerceAtLeast(0).toDouble()
    }

    private fun credit(report: WorkDay, target: Double): Double? = when (report.type) {
        DayType.WORK -> worked(report)?.let { if (report.shortFast) it + (target - SHORT_FAST_MINUTES).coerceAtLeast(0.0) else it }
        DayType.LEARNING -> settings.dailyMinutes.toDouble()
        DayType.VACATION, DayType.SICK, DayType.CHOICE -> target
        DayType.ABSENT -> 0.0
    }

    private fun baseTarget(date: LocalDate): Double {
        if (date.dayOfWeek == DayOfWeek.FRIDAY || date.dayOfWeek == DayOfWeek.SATURDAY) return 0.0
        val special = calendar[date] ?: return settings.dailyMinutes.toDouble()
        return when (special.kind) {
            CalendarKind.PAID_OFF, CalendarKind.COLLECTIVE_VACATION -> 0.0
            CalendarKind.SHORT -> ((special.until ?: DAY_START).minutes() - DAY_START.minutes()).coerceAtLeast(0).toDouble()
            CalendarKind.HOLIDAY_EVE -> settings.holidayEveMinutes.toDouble()
            CalendarKind.CHOL_HAMOED -> settings.cholHamoedMinutes.toDouble()
            CalendarKind.FAST, CalendarKind.CHOICE_DAY, CalendarKind.INFO -> settings.dailyMinutes.toDouble()
        }
    }

    /** Spreads the month's target over its days. The whole month counts, also days before the first tracked one. */
    private fun factor(month: YearMonth, dates: List<LocalDate>): Double {
        val base = dates.sumOf(::baseTarget)
        val deducted = dates.filter { it.dayOfWeek != DayOfWeek.FRIDAY && it.dayOfWeek != DayOfWeek.SATURDAY }
            .sumOf { (settings.dailyMinutes - baseTarget(it)).coerceAtLeast(0.0) }
        val target = settings.monthlyTargets[month]?.toDouble()
            ?: if (settings.annualMinutes > 0) settings.annualMinutes / 12.0 - deducted else 0.0
        return if (target > 0 && base > 0) target / base else 1.0
    }

    private fun LocalTime.minutes(): Int = hour * 60 + minute

    private companion object {
        const val SHORT_FAST_MINUTES = 390.0
        val DAY_START: LocalTime = LocalTime.of(7, 30)
    }
}
