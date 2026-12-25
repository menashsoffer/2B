package com.menash.myself.feature.hours

import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class HoursDraftTest {
    private val today = LocalDate.of(2026, 12, 23)
    private fun time(text: String) = LocalTime.parse(text)
    private fun build(vararg punches: Pair<String, String>, date: LocalDate = today, change: DayDraft.() -> DayDraft = { this }) =
        buildDay(DayDraft(date, punches = punches.map { (a, b) -> PunchDraft(a, b) }).change(), today)
    private fun error(result: DayResult) = (result as DayResult.Invalid).error
    private fun day(result: DayResult) = (result as DayResult.Valid).day

    @Test
    fun times_areReadHoweverTheyAreTyped() {
        assertEquals(listOf(450, 450, 450, 480, 1440), listOf("7:30", "0730", " 730 ", "8", "24:00").map(::parseMinutes))
        listOf("", "7:3", "25", "7:60", "8.5", "abc", "24:01").forEach { assertNull(it, parseMinutes(it)) }
    }

    @Test
    fun aDay_isBuiltSorted_andBlankRowsAreIgnored() {
        val built = day(build("13:00" to "1600", "730" to "12:00", "" to "") { copy(note = " הערה ", required = "6:00", shortFast = true) })
        assertEquals(listOf(Punch(time("07:30"), time("12:00")), Punch(time("13:00"), time("16:00"))), built.punches)
        assertEquals("הערה", built.note)
        assertEquals(360, built.requiredMinutes)
        assertEquals(built, day(buildDay(dayDraftOf(today, built), today)))
    }

    @Test
    fun everyMistake_hasItsOwnAnswer() {
        assertEquals(DayError.EMPTY, error(build("" to "")))
        assertEquals(DayError.TIME, error(build("7:75" to "")))
        assertEquals(DayError.TIME, error(build("7:00" to "24:00")))
        assertEquals(DayError.TIME, error(build("" to "12:00")))
        assertEquals(DayError.ORDER, error(build("12:00" to "12:00")))
        assertEquals(DayError.OVERLAP, error(build("7:00" to "12:00", "11:00" to "13:00")))
        assertEquals(DayError.OPEN, error(build("7:00" to "", "11:00" to "13:00")))
        assertEquals(DayError.OPEN, error(build("7:00" to "", date = today.minusDays(1))))
        assertEquals(DayError.LENGTH, error(build("7:00" to "12:00") { copy(required = "x") }))
        assertEquals(DayError.LENGTH, error(build("7:00" to "12:00") { copy(total = "x") }))
        assertNull(day(build("7:00" to "")).punches.single().end)
    }

    @Test
    fun onlyAWorkDay_keepsHours() {
        val vacation = day(build("7:00" to "x") { copy(type = DayType.VACATION, total = "x") })
        assertEquals(WorkDay(today, DayType.VACATION), vacation)
        val typed = day(build("" to "") { copy(total = "830") })
        assertEquals(510, typed.manualMinutes)
        assertEquals("8:30", dayDraftOf(today, typed).total)
        assertEquals(listOf(PunchDraft()), dayDraftOf(today, null).punches)
    }

    @Test
    fun settings_comeBackAsTyped_andBadOnesAreRefused() {
        val month = YearMonth.of(2026, 12)
        val base = HoursSettings(monthlyTargets = mapOf(month to 9_000, month.plusMonths(1) to 60))
        val draft = settingsDraftOf(base, month)
        assertEquals("150:00", draft.monthTarget)
        assertEquals(base, buildSettings(draft, base, month))
        val cleared = buildSettings(draft.copy(monthTarget = "", breakMinutes = "30", annual = "2100"), base, month)!!
        assertEquals(mapOf(month.plusMonths(1) to 60), cleared.monthlyTargets)
        assertEquals(30, cleared.breakMinutes)
        assertEquals(2_100 * 60, cleared.annualMinutes)
        listOf(
            draft.copy(monthTarget = "0"), draft.copy(annual = ""), draft.copy(daily = "0"), draft.copy(daily = "25"),
            draft.copy(breakMinutes = "x"), draft.copy(quota = "1:70"), draft.copy(from = "x"), draft.copy(from = "20:00"),
        ).forEach { assertNull(it.toString(), buildSettings(it, base, month)) }
    }

    @Test
    fun theClock_opensClosesAndReopens() {
        fun step(now: String, report: WorkDay?) = clockStep(today, LocalTime.parse(now), report)
        fun written(step: ClockStep) = (step as ClockStep.Write).day
        val open = written(step("07:30:45", null))!!
        assertEquals(listOf(Punch(time("07:30"))), open.punches)
        val closed = written(step("12:00", open))!!
        assertEquals(listOf(Punch(time("07:30"), time("12:00"))), closed.punches)
        val again = written(step("13:00", closed))!!
        assertEquals(Punch(time("13:00")), again.punches.last())
        // A second tap in the same minute takes the entry back.
        assertNull(written(step("07:30:59", open)))
        assertEquals(closed, written(step("13:00", again)))
        assertEquals(open.punches, written(step("07:30", open.copy(punches = emptyList())))!!.punches)
    }

    @Test
    fun theClock_asksWhenItCannotTell() {
        val open = WorkDay(today, DayType.WORK, listOf(Punch(time("10:00"))))
        val closed = WorkDay(today, DayType.WORK, listOf(Punch(time("08:00"), time("10:00"))))
        listOf(open, closed, WorkDay(today, DayType.SICK), WorkDay(today, DayType.WORK, manualMinutes = 60))
            .forEach { assertEquals(ClockStep.Ask, clockStep(today, time("09:00"), it)) }
    }
}
