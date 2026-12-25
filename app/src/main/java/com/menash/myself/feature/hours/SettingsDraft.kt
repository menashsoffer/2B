package com.menash.myself.feature.hours

import com.menash.myself.feature.hours.domain.HoursSettings
import java.time.YearMonth

/** The settings as typed. [monthTarget] belongs to one month; empty means the calculated target. */
data class SettingsDraft(
    val monthTarget: String,
    val annual: String,
    val daily: String,
    val breakMinutes: String,
    val quota: String,
    val from: String,
    val to: String,
)

data class SettingsEditor(
    val month: YearMonth,
    val draft: SettingsDraft,
    val invalid: Boolean = false,
    val saving: Boolean = false,
    val saveError: String? = null,
)

fun settingsDraftOf(settings: HoursSettings, month: YearMonth) = SettingsDraft(
    monthTarget = settings.monthlyTargets[month]?.let(::typedMinutes).orEmpty(),
    annual = typedMinutes(settings.annualMinutes),
    daily = typedMinutes(settings.dailyMinutes),
    breakMinutes = settings.breakMinutes.toString(),
    quota = typedMinutes(settings.overtimeQuotaMinutes),
    from = settings.windowStart.toString(),
    to = settings.windowEnd.toString(),
)

private val longHours = Regex("""(\d{1,4})(?::([0-5]\d))?""")

/** 173 or 173:20. Unlike a day's hours, the colon is needed, because 1732 could be either. */
private fun parseHours(text: String): Int? {
    val (hours, minutes) = (longHours.matchEntire(text.trim()) ?: return null).destructured
    return hours.toInt() * 60 + minutes.ifEmpty { "0" }.toInt()
}

/** Null when any field is unreadable or makes no sense. What the form does not show is kept from [base]. */
fun buildSettings(draft: SettingsDraft, base: HoursSettings, month: YearMonth): HoursSettings? {
    val target = if (draft.monthTarget.isBlank()) null else parseHours(draft.monthTarget)?.takeIf { it > 0 } ?: return null
    val from = parseTime(draft.from) ?: return null
    val to = parseTime(draft.to)?.takeIf { it > from } ?: return null
    return base.copy(
        annualMinutes = parseHours(draft.annual) ?: return null,
        dailyMinutes = parseMinutes(draft.daily)?.takeIf { it > 0 } ?: return null,
        breakMinutes = draft.breakMinutes.trim().toIntOrNull()?.takeIf { it in 0..240 } ?: return null,
        overtimeQuotaMinutes = parseHours(draft.quota) ?: return null,
        windowStart = from,
        windowEnd = to,
        monthlyTargets = if (target == null) base.monthlyTargets - month else base.monthlyTargets + (month to target),
    )
}
