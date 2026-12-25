package com.menash.myself.feature.hours.data

import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

enum class HoursSource { APP, CLAUDE }

/** One write to one day, kept so it can be undone. Null [before] means the day was new; null [after], deleted. */
data class HoursUpdate(
    val id: String,
    val date: LocalDate,
    val source: HoursSource,
    val at: Long,
    val before: WorkDay?,
    val after: WorkDay?,
    val undone: Boolean = false,
)

/**
 * users/{uid}/private/attendance/items/{date}, .../attendanceSettings/items/current, .../hoursUpdates/items/{id}.
 * Reading is strict: a broken document throws [IllegalArgumentException] and is reported, never filled in.
 */
object HoursDocuments {
    const val DAYS = "attendance"
    const val SETTINGS = "attendanceSettings"
    const val UPDATES = "hoursUpdates"
    const val SETTINGS_ID = "current"
    const val VERSION = 1L

    fun encode(day: WorkDay): Map<String, Any> = buildMap {
        put("type", day.type.name)
        put("punches", day.punches.map { punch -> buildMap { put("in", punch.start.toString()); punch.end?.let { put("out", it.toString()) } } })
        day.manualMinutes?.let { put("manualMinutes", it.toLong()) }
        day.requiredMinutes?.let { put("requiredMinutes", it.toLong()) }
        put("note", day.note)
        put("shortFast", day.shortFast)
        put("v", VERSION)
    }

    fun day(id: String, data: Map<String, Any?>): WorkDay = strict("day $id") {
        checkVersion(data)
        WorkDay(
            date = LocalDate.parse(id),
            type = DayType.valueOf(data["type"] as String),
            punches = (data["punches"] as List<*>? ?: emptyList<Any>()).map { raw ->
                val punch = raw as Map<*, *>
                Punch(LocalTime.parse(punch["in"] as String), (punch["out"] as String?)?.let(LocalTime::parse))
            },
            manualMinutes = minutes(data["manualMinutes"]),
            requiredMinutes = minutes(data["requiredMinutes"]),
            note = data["note"] as String? ?: "",
            shortFast = data["shortFast"] as Boolean? ?: false,
        )
    }

    fun encode(settings: HoursSettings): Map<String, Any> = mapOf(
        "start" to settings.start.toString(),
        "annualMinutes" to settings.annualMinutes.toLong(),
        "dailyMinutes" to settings.dailyMinutes.toLong(),
        "holidayEveMinutes" to settings.holidayEveMinutes.toLong(),
        "cholHamoedMinutes" to settings.cholHamoedMinutes.toLong(),
        "breakMinutes" to settings.breakMinutes.toLong(),
        "overtimeQuotaMinutes" to settings.overtimeQuotaMinutes.toLong(),
        "windowStart" to settings.windowStart.toString(),
        "windowEnd" to settings.windowEnd.toString(),
        "monthlyTargets" to settings.monthlyTargets.entries.associate { (month, value) -> month.toString() to value.toLong() },
        "v" to VERSION,
    )

    fun settings(data: Map<String, Any?>): HoursSettings = strict("settings") {
        checkVersion(data)
        fun required(key: String): Int = requireNotNull(minutes(data[key])) { "Missing $key" }
        HoursSettings(
            start = LocalDate.parse(data["start"] as String),
            annualMinutes = required("annualMinutes"),
            dailyMinutes = required("dailyMinutes"),
            holidayEveMinutes = required("holidayEveMinutes"),
            cholHamoedMinutes = required("cholHamoedMinutes"),
            breakMinutes = required("breakMinutes"),
            overtimeQuotaMinutes = required("overtimeQuotaMinutes"),
            windowStart = LocalTime.parse(data["windowStart"] as String),
            windowEnd = LocalTime.parse(data["windowEnd"] as String),
            monthlyTargets = (data["monthlyTargets"] as Map<*, *>? ?: emptyMap<Any, Any>()).entries.associate { (month, value) ->
                YearMonth.parse(month as String) to requireNotNull(minutes(value)) { "Empty target" }
            },
        )
    }

    fun encode(update: HoursUpdate): Map<String, Any> = buildMap {
        put("date", update.date.toString())
        put("source", update.source.name)
        put("at", update.at)
        update.before?.let { put("before", encode(it)) }
        update.after?.let { put("after", encode(it)) }
        put("undone", update.undone)
        put("v", VERSION)
    }

    @Suppress("UNCHECKED_CAST")
    fun update(id: String, data: Map<String, Any?>): HoursUpdate = strict("update $id") {
        checkVersion(data)
        val date = data["date"] as String
        HoursUpdate(
            id = id,
            date = LocalDate.parse(date),
            source = HoursSource.valueOf(data["source"] as String),
            at = (data["at"] as Number).toLong(),
            before = (data["before"] as Map<String, Any?>?)?.let { day(date, it) },
            after = (data["after"] as Map<String, Any?>?)?.let { day(date, it) },
            undone = data["undone"] as Boolean? ?: false,
        )
    }

    private fun minutes(value: Any?): Int? {
        if (value == null) return null
        val number = (value as Number).toLong()
        require(number in 0..1_000_000) { "Minutes out of range: $number" }
        return number.toInt()
    }

    private fun checkVersion(data: Map<String, Any?>) {
        val version = (data["v"] as Number?)?.toLong() ?: VERSION
        require(version <= VERSION) { "Written by a newer app (v$version)" }
    }

    private fun <T> strict(what: String, read: () -> T): T = try {
        read()
    } catch (e: RuntimeException) {
        // Bad casts, missing fields, unknown names and unreadable times all mean one thing: not our document.
        throw IllegalArgumentException("Unreadable $what", e)
    }
}
