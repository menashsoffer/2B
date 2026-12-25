package com.menash.myself.feature.hours.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.feature.hours.DayError
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.WorkDay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val dayName = DateTimeFormatter.ofPattern("EEEE d.M", Locale.forLanguageTag("he"))

internal fun dayTitle(date: LocalDate): String = date.format(dayName)

/** Keeps times and signs left to right inside Hebrew text. */
private fun ltr(text: String): String = "\u2066$text\u2069"

/** Minutes as 7:32, rounded once, here. */
internal fun hoursText(minutes: Double): String {
    val rounded = minutes.roundToInt()
    val text = "%d:%02d".format(Locale.ROOT, abs(rounded) / 60, abs(rounded) % 60)
    return if (rounded < 0) ltr("-$text") else text
}

internal fun signedHours(minutes: Double): String =
    if (minutes.roundToInt() > 0) ltr("+" + hoursText(minutes)) else hoursText(minutes)

internal fun typeLabel(type: DayType): Int = when (type) {
    DayType.WORK -> R.string.hours_type_work
    DayType.VACATION -> R.string.hours_type_vacation
    DayType.SICK -> R.string.hours_type_sick
    DayType.LEARNING -> R.string.hours_type_learning
    DayType.CHOICE -> R.string.hours_type_choice
    DayType.ABSENT -> R.string.hours_type_absent
}

internal fun errorText(error: DayError): Int = when (error) {
    DayError.TIME -> R.string.hours_error_time
    DayError.ORDER -> R.string.hours_error_order
    DayError.OVERLAP -> R.string.hours_error_overlap
    DayError.OPEN -> R.string.hours_error_open
    DayError.LENGTH -> R.string.hours_error_length
    DayError.EMPTY -> R.string.hours_error_empty
    DayError.CHANGED -> R.string.hours_error_changed
}

/** What was reported, in one line: the clock times, a typed total, or the kind of day. */
@Composable
internal fun reportText(day: WorkDay): String {
    if (day.type != DayType.WORK) return stringResource(typeLabel(day.type))
    if (day.punches.isEmpty()) return day.manualMinutes?.let { hoursText(it.toDouble()) } ?: stringResource(R.string.hours_type_work)
    val parts = mutableListOf<String>()
    for (punch in day.punches) {
        val end = punch.end
        parts += if (end == null) stringResource(R.string.hours_open_punch, punch.start.toString()) else ltr("${punch.start}–$end")
    }
    return parts.joinToString(" · ")
}
