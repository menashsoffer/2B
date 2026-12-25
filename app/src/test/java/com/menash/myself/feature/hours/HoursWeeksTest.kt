package com.menash.myself.feature.hours

import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursCalculator
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.hours.domain.calendarRows
import com.menash.myself.feature.hours.domain.hoursByWeek
import com.menash.myself.feature.hours.domain.paceShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The month as weeks and as a calendar. December 2026 starts on a Tuesday. */
class HoursWeeksTest {
    private val december = YearMonth.of(2026, 12)

    private fun month(vararg days: Int, today: Int = 16): MonthHours {
        val reports = days.map { WorkDay(december.atDay(it), DayType.WORK, manualMinutes = 480) }.associateBy { it.date }
        return HoursCalculator(HoursSettings()).month(december, reports, december.atDay(today))
    }

    @Test
    fun weeks_runSundayToThursday_andEmptyOnesAreLeftOut() {
        val weeks = hoursByWeek(month(1, 2, 15))
        assertEquals(listOf(1 to 3, 13 to 17), weeks.map { it.from.dayOfMonth to it.to.dayOfMonth })
        assertEquals(960.0, weeks.first().credited, 0.001)
    }

    @Test
    fun theCalendar_hasFiveColumns_untilAWeekendWasWorked() {
        val rows = calendarRows(month(1))
        assertEquals(5, rows.first().size)
        assertEquals(listOf(null, null, 1, 2, 3), rows.first().map { it?.date?.dayOfMonth })
        assertEquals(6, calendarRows(month(4)).first().size) // Friday
        assertEquals(LocalDate.of(2026, 12, 31), rows.last().last()?.date)
    }

    @Test
    fun pace_isWhereTheMonthShouldBeToday() {
        val behind = month(1)
        assertEquals((behind.credited - behind.balance) / behind.target, paceShare(behind)!!.toDouble(), 0.0001)
        assertNull(paceShare(behind.copy(target = 0.0)))
    }
}
