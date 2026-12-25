package com.menash.myself.feature.hours.domain

import java.time.LocalDate
import java.time.LocalTime

enum class CalendarKind {
    /** No work, paid by the municipality. */
    PAID_OFF,

    /** No work, taken from the vacation days. */
    COLLECTIVE_VACATION,

    /** Work ends early, at [CalendarDay.until]. */
    SHORT,
    HOLIDAY_EVE,
    CHOL_HAMOED,

    /** These three keep the regular target. */
    FAST,
    CHOICE_DAY,
    INFO,
}

data class CalendarDay(val date: LocalDate, val name: String, val kind: CalendarKind, val until: LocalTime? = null)

/**
 * Special days by date. [verifiedYears] come from the municipality's circular of that year. 2027 repeats the 2026
 * circular on the dates of 2027 until its own arrives, so it is an estimate; the two agreed summer days are left
 * out because their dates cannot be worked out. A year with no days here is an estimate too.
 */
class WorkCalendar(days: List<CalendarDay>, private val verifiedYears: Set<Int>) {
    private val byDate = days.associateBy { it.date }

    operator fun get(date: LocalDate): CalendarDay? = byDate[date]

    fun isVerified(year: Int): Boolean = year in verifiedYears

    companion object {
        val Municipality = WorkCalendar(circular2026 + estimate2027, verifiedYears = setOf(2026))
    }
}

private fun day(date: String, name: String, kind: CalendarKind, until: String? = null) =
    CalendarDay(LocalDate.parse(date), name, kind, until?.let(LocalTime::parse))

private val circular2026 = listOf(
    day("2026-12-04", "ערב חנוכה", CalendarKind.SHORT, "13:00"),
    day("2026-12-20", "צום עשרה בטבת", CalendarKind.FAST),
)

private val estimate2027 = listOf(
    day("2027-03-22", "תענית אסתר", CalendarKind.FAST),
    day("2027-03-23", "פורים", CalendarKind.PAID_OFF),
    day("2027-03-24", "שושן פורים", CalendarKind.CHOICE_DAY),
    day("2027-04-20", "יום לפני ערב פסח", CalendarKind.PAID_OFF),
    day("2027-04-21", "ערב פסח", CalendarKind.PAID_OFF),
    day("2027-04-22", "פסח", CalendarKind.PAID_OFF),
    day("2027-04-25", "חול המועד פסח", CalendarKind.COLLECTIVE_VACATION),
    day("2027-04-26", "חול המועד פסח", CalendarKind.COLLECTIVE_VACATION),
    day("2027-04-27", "ערב שביעי של פסח", CalendarKind.COLLECTIVE_VACATION),
    day("2027-04-28", "שביעי של פסח", CalendarKind.PAID_OFF),
    day("2027-04-29", "מימונה", CalendarKind.CHOICE_DAY),
    day("2027-05-04", "יום השואה", CalendarKind.CHOICE_DAY),
    day("2027-05-11", "יום הזיכרון", CalendarKind.SHORT, "13:00"),
    day("2027-05-12", "יום העצמאות", CalendarKind.PAID_OFF),
    day("2027-05-25", "ל״ג בעומר", CalendarKind.CHOICE_DAY),
    day("2027-06-10", "ערב שבועות", CalendarKind.PAID_OFF),
    day("2027-07-22", "צום י״ז בתמוז", CalendarKind.FAST),
    day("2027-08-12", "תשעה באב", CalendarKind.PAID_OFF),
    day("2027-10-03", "ראש השנה ב׳", CalendarKind.PAID_OFF),
    day("2027-10-04", "צום גדליה", CalendarKind.FAST),
    day("2027-10-10", "ערב יום כיפור", CalendarKind.PAID_OFF),
    day("2027-10-11", "יום כיפור", CalendarKind.PAID_OFF),
    day("2027-10-17", "חול המועד סוכות", CalendarKind.COLLECTIVE_VACATION),
    day("2027-10-18", "חול המועד סוכות", CalendarKind.COLLECTIVE_VACATION),
    day("2027-10-19", "חול המועד סוכות", CalendarKind.COLLECTIVE_VACATION),
    day("2027-10-20", "חול המועד סוכות", CalendarKind.COLLECTIVE_VACATION),
    day("2027-10-21", "חול המועד סוכות", CalendarKind.COLLECTIVE_VACATION),
)
