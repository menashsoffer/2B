package com.menash.myself.feature.hours.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

enum class DayType { WORK, VACATION, SICK, LEARNING, CHOICE, ABSENT }

/** One entry and exit on the clock. [end] is null while still at work. */
data class Punch(val start: LocalTime, val end: LocalTime? = null)

/** What was reported for one day. A day with no document was not reported, which is different from zero hours. */
data class WorkDay(
    val date: LocalDate,
    val type: DayType,
    val punches: List<Punch> = emptyList(),
    /** Typed total, used only when no punch is closed. */
    val manualMinutes: Int? = null,
    /** Replaces this day's own target and changes no other day. */
    val requiredMinutes: Int? = null,
    val note: String = "",
    /** A fast on which six and a half hours count as a full day. */
    val shortFast: Boolean = false,
)

/** Hours are kept in minutes. The defaults are the ones of the attendance site this replaces. */
data class HoursSettings(
    val start: LocalDate = LocalDate.of(2026, 12, 1),
    val annualMinutes: Int = 2_080 * 60,
    val dailyMinutes: Int = 8 * 60,
    val holidayEveMinutes: Int = 8 * 60,
    val cholHamoedMinutes: Int = 8 * 60,
    val breakMinutes: Int = 0,
    val overtimeQuotaMinutes: Int = 40 * 60,
    val windowStart: LocalTime = LocalTime.of(7, 0),
    val windowEnd: LocalTime = LocalTime.of(19, 0),
    /** The target printed on a payslip wins over the calculation. */
    val monthlyTargets: Map<YearMonth, Int> = emptyMap(),
)
