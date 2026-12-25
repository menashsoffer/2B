package com.menash.myself.feature.export

import com.menash.myself.core.export.ExportCell
import com.menash.myself.core.export.ExportSheet
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val hoursHeader = listOf("תאריך", "סוג", "כניסה", "יציאה", "שעות", "הערה")
private val clock = DateTimeFormatter.ofPattern("HH:mm")

internal fun hoursSheet(input: ExportInput): ExportSheet? {
    val days = input.hours.days.values.sortedByDescending { it.date }
    val rows = days.flatMap(::dayRows)
    return sheet("שעות עבודה", hoursHeader, rows)
}

private fun dayRows(day: WorkDay): List<List<ExportCell?>> {
    if (day.punches.isEmpty()) {
        return listOf(hourRow(day, punch = null, note = day.note, first = true))
    }
    return day.punches.mapIndexed { index, punch -> hourRow(day, punch, day.note, first = index == 0) }
}

private fun hourRow(day: WorkDay, punch: Punch?, note: String, first: Boolean): List<ExportCell?> = listOf(
    date(day.date),
    text(dayTypeWord(day.type)),
    punch?.let { text(it.start.format(clock)) },
    punch?.end?.let { text(it.format(clock)) },
    hoursCell(day, punch),
    if (first) textOrNull(note) else null,
)

private fun hoursCell(day: WorkDay, punch: Punch?): ExportCell? = when {
    punch != null -> punch.end?.let { end ->
        punchMinutes(punch.start, end).takeIf { it > 0 }?.let { ExportCell.Duration(it) }
    }
    day.manualMinutes != null -> ExportCell.Duration(day.manualMinutes)
    else -> null
}

/** Punch length from start to end, with no break deducted. */
internal fun punchMinutes(start: LocalTime, end: LocalTime): Int = ChronoUnit.MINUTES.between(start, end).toInt()
