package com.menash.myself.feature.hours

import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import java.time.LocalDate
import java.time.LocalTime

data class PunchDraft(val start: String = "", val end: String = "") {
    val blank: Boolean get() = start.isBlank() && end.isBlank()
}

/** A day while it is being typed. Times are typed as 7:30, 07:30 or 730. */
data class DayDraft(
    val date: LocalDate,
    val type: DayType = DayType.WORK,
    val punches: List<PunchDraft> = listOf(PunchDraft()),
    val total: String = "",
    val required: String = "",
    val note: String = "",
    val shortFast: Boolean = false,
)

enum class DayError { TIME, ORDER, OVERLAP, OPEN, LENGTH, EMPTY, CHANGED }

sealed interface DayResult {
    data class Valid(val day: WorkDay) : DayResult
    data class Invalid(val error: DayError) : DayResult
}

fun dayDraftOf(date: LocalDate, day: WorkDay?): DayDraft = if (day == null) DayDraft(date) else DayDraft(
    date = date,
    type = day.type,
    punches = day.punches.map { PunchDraft(it.start.toString(), it.end?.toString().orEmpty()) }.ifEmpty { listOf(PunchDraft()) },
    total = day.manualMinutes?.let(::typedMinutes).orEmpty(),
    required = day.requiredMinutes?.let(::typedMinutes).orEmpty(),
    note = day.note,
    shortFast = day.shortFast,
)

internal fun typedMinutes(minutes: Int): String = "%d:%02d".format(java.util.Locale.ROOT, minutes / 60, minutes % 60)

private val typed = Regex("""(\d{1,2})(?::?(\d{2}))?""")

/** Hours and minutes as typed; null when unreadable. */
internal fun parseMinutes(text: String): Int? {
    val (hours, minutes) = (typed.matchEntire(text.trim()) ?: return null).destructured
    val rest = minutes.ifEmpty { "0" }.toInt()
    return if (rest > 59) null else (hours.toInt() * 60 + rest).takeIf { it <= 24 * 60 }
}

internal fun parseTime(text: String): LocalTime? = parseMinutes(text)?.takeIf { it < 24 * 60 }?.let { LocalTime.of(it / 60, it % 60) }

/** Only a work day keeps its hours; an exit may be missing only today, on the last entry. */
fun buildDay(draft: DayDraft, today: LocalDate): DayResult {
    val required = if (draft.required.isBlank()) null else parseMinutes(draft.required) ?: return DayResult.Invalid(DayError.LENGTH)
    if (draft.type != DayType.WORK) {
        return DayResult.Valid(WorkDay(draft.date, draft.type, requiredMinutes = required, note = draft.note.trim()))
    }
    val total = if (draft.total.isBlank()) null else parseMinutes(draft.total) ?: return DayResult.Invalid(DayError.LENGTH)
    val punches = draft.punches.filterNot { it.blank }.map { punch ->
        val start = parseTime(punch.start) ?: return DayResult.Invalid(DayError.TIME)
        val end = if (punch.end.isBlank()) null else parseTime(punch.end) ?: return DayResult.Invalid(DayError.TIME)
        if (end != null && end <= start) return DayResult.Invalid(DayError.ORDER)
        Punch(start, end)
    }.sortedBy { it.start }
    if (punches.isEmpty() && total == null) return DayResult.Invalid(DayError.EMPTY)
    punches.zipWithNext { earlier, later ->
        if (earlier.end == null) return DayResult.Invalid(DayError.OPEN)
        if (later.start < earlier.end) return DayResult.Invalid(DayError.OVERLAP)
    }
    if (punches.lastOrNull()?.let { it.end == null } == true && draft.date != today) return DayResult.Invalid(DayError.OPEN)
    return DayResult.Valid(WorkDay(draft.date, DayType.WORK, punches, total, required, draft.note.trim(), draft.shortFast))
}

/** What the clock button does now. */
sealed interface ClockStep {
    /** Null [day] removes a day whose only entry was taken back within the same minute. */
    data class Write(val day: WorkDay?) : ClockStep

    /** The clock cannot tell what is right, so the day opens for editing. */
    data object Ask : ClockStep
}

fun clockStep(today: LocalDate, now: LocalTime, report: WorkDay?): ClockStep {
    val minute = now.withSecond(0).withNano(0)
    if (report == null) return ClockStep.Write(WorkDay(today, DayType.WORK, listOf(Punch(minute))))
    if (report.type != DayType.WORK || report.manualMinutes != null) return ClockStep.Ask
    val last = report.punches.lastOrNull() ?: return ClockStep.Write(report.copy(punches = listOf(Punch(minute))))
    val end = last.end
    return when {
        end != null && minute < end -> ClockStep.Ask
        end != null -> ClockStep.Write(report.copy(punches = report.punches + Punch(minute)))
        minute > last.start -> ClockStep.Write(report.copy(punches = report.punches.dropLast(1) + last.copy(end = minute)))
        minute < last.start -> ClockStep.Ask
        report.punches.size > 1 -> ClockStep.Write(report.copy(punches = report.punches.dropLast(1)))
        else -> ClockStep.Write(null)
    }
}
