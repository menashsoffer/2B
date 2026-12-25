package com.menash.myself.feature.hours

import com.menash.myself.feature.hours.domain.CalendarDay
import com.menash.myself.feature.hours.domain.CalendarKind
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursCalculator
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkCalendar
import com.menash.myself.feature.hours.domain.WorkDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlin.math.roundToInt

/** Every report here is made up. */
class HoursCalculatorTest {
    private val december = YearMonth.of(2026, 12)
    private val calculator = HoursCalculator(HoursSettings())
    private val beforeAll = LocalDate.of(2026, 12, 1)
    private fun on(day: Int) = LocalDate.of(2026, 12, day)
    private fun time(text: String) = LocalTime.parse(text)
    private fun work(day: Int, vararg punches: Pair<String, String?>) =
        WorkDay(on(day), DayType.WORK, punches.map { (a, b) -> Punch(time(a), b?.let(::time)) })
    private fun month(vararg days: WorkDay, today: LocalDate = beforeAll, with: HoursCalculator = calculator) =
        with.month(december, days.associateBy { it.date }, today)
    private fun assertMinutes(expected: Double, actual: Double?) = assertEquals(expected, actual ?: Double.NaN, 0.001)
    private val full = 10_400.0 / 23

    @Test
    fun december2026_withNoReports_matchesTheSite() {
        val month = month()
        assertEquals(23, month.days.count { it.target > 0 })
        assertMinutes(10_400.0, month.target)
        assertEquals(7 * 60 + 32, month.days.first { it.target > 0 }.target.roundToInt())
        assertEquals(23, month.daysLeft)
        assertMinutes(full, month.neededPerDay)
        assertTrue(month.verified)
        assertTrue(month.unreported.isEmpty())
    }

    @Test
    fun workedTime_isClippedToTheWindow_andPairsAddUp() {
        assertMinutes(720.0, calculator.worked(work(2, "06:10" to "21:00")))
        assertMinutes(300.0, calculator.worked(work(2, "08:00" to "10:00", "11:00" to "14:00")))
        assertMinutes(0.0, calculator.worked(work(2, "05:00" to "06:30")))
        assertMinutes(120.0, calculator.worked(work(2, "08:00" to "10:00", "11:00" to null)))
    }

    @Test
    fun openPunch_isNotReportedYet_andTypedHoursFillIn() {
        assertNull(calculator.worked(work(2, "08:00" to null)))
        assertMinutes(200.0, calculator.worked(work(2, "08:00" to null).copy(manualMinutes = 200)))
        assertMinutes(120.0, calculator.worked(work(2, "08:00" to "10:00").copy(manualMinutes = 200)))
        assertNull(calculator.worked(WorkDay(on(2), DayType.WORK)))
    }

    @Test
    fun aBreak_comesOffClosedPunches_neverBelowZero_andNotOffTypedHours() {
        val withBreak = HoursCalculator(HoursSettings(breakMinutes = 30))
        assertMinutes(90.0, withBreak.worked(work(2, "08:00" to "10:00")))
        assertMinutes(0.0, withBreak.worked(work(2, "08:00" to "08:20")))
        assertMinutes(200.0, withBreak.worked(WorkDay(on(2), DayType.WORK, manualMinutes = 200)))
    }

    @Test
    fun everyDayType_hasItsOwnCredit() {
        val month = month(
            WorkDay(on(1), DayType.VACATION), WorkDay(on(2), DayType.SICK), WorkDay(on(3), DayType.CHOICE),
            WorkDay(on(6), DayType.LEARNING), WorkDay(on(7), DayType.ABSENT), today = on(8),
        )
        val credit = month.days.associate { it.date.dayOfMonth to it.credit }
        listOf(1, 2, 3).forEach { assertMinutes(full, credit[it]) }
        assertMinutes(480.0, credit[6])
        assertMinutes(0.0, credit[7])
        assertTrue(month.unreported.isEmpty())
        // Learning gives more than the target but is not overtime; only absence is short.
        assertMinutes(0.0, month.overtime)
        assertMinutes(full, month.shortfall)
        assertMinutes(480 - 2 * full, month.balance)
    }

    @Test
    fun shortFast_countsSixAndAHalfHoursAsAFullDay() {
        val day = month(work(20, "07:30" to "14:00").copy(shortFast = true)).days[19]
        assertMinutes(day.target, day.credit)
        assertEquals(CalendarKind.FAST, day.calendar?.kind)
    }

    @Test
    fun pastDayWithNoReport_isShortAndUnreported_todayWaitsForItsCredit() {
        val month = month(work(1, "07:00" to "17:00"), today = on(3))
        assertEquals(listOf(on(2)), month.unreported)
        assertMinutes(600 - 2 * full, month.balance)
        assertMinutes(600 - full, month.overtime)
        assertMinutes(full, month.shortfall)
        assertEquals(21, month.daysLeft)
        assertMinutes((10_400 - 600.0) / 21, month.neededPerDay)
        val today = month(work(3, "07:00" to "08:00"), today = on(3))
        assertMinutes(60 - 3 * full, today.balance)
        assertEquals(20, today.daysLeft)
    }

    @Test
    fun aFutureCredit_lowersWhatIsNeeded_butNotTheBalance() {
        val month = month(WorkDay(on(30), DayType.LEARNING), today = on(1))
        assertMinutes(0.0, month.balance)
        assertMinutes((10_400 - 480.0) / 22, month.neededPerDay)
    }

    @Test
    fun afterTheMonth_thereIsNothingToSpread() {
        val month = month(work(1, "07:00" to "17:00"), today = LocalDate.of(2027, 1, 1))
        assertEquals(0, month.daysLeft)
        assertNull(month.neededPerDay)
        assertMinutes(10_400 - 600.0, month.missing)
    }

    @Test
    fun aFinishedTarget_needsNothingMore() {
        val done = HoursCalculator(HoursSettings(monthlyTargets = mapOf(december to 300)))
        val month = month(work(1, "07:00" to "17:00"), today = on(2), with = done)
        assertMinutes(300.0, month.target)
        assertMinutes(0.0, month.neededPerDay)
        assertTrue(month.missing < 0)
    }

    @Test
    fun anOverriddenDay_changesOnlyItself() {
        val month = month(work(1, "08:00" to "10:00").copy(requiredMinutes = 120))
        assertMinutes(120.0, month.days[0].target)
        assertMinutes(full, month.days[1].target)
    }

    @Test
    fun startingMidMonth_keepsTheDailyTarget() {
        val late = HoursCalculator(HoursSettings(start = on(20)))
        val month = month(with = late)
        assertMinutes(0.0, month.days[1].target)
        assertMinutes(full, month.days[20].target)
        assertMinutes(10 * full, month.target)
    }

    @Test
    fun specialDays_lowerTheMonth_andShortDaysCountFromHalfPastSeven() {
        val kinds = listOf(
            CalendarDay(on(1), "א", CalendarKind.PAID_OFF), CalendarDay(on(2), "ב", CalendarKind.COLLECTIVE_VACATION),
            CalendarDay(on(3), "ג", CalendarKind.SHORT, time("12:30")), CalendarDay(on(6), "ד", CalendarKind.HOLIDAY_EVE),
            CalendarDay(on(7), "ה", CalendarKind.CHOL_HAMOED), CalendarDay(on(8), "ו", CalendarKind.INFO),
        )
        val settings = HoursSettings(holidayEveMinutes = 240, cholHamoedMinutes = 300)
        val month = month(with = HoursCalculator(settings, WorkCalendar(kinds, emptySet())))
        // 480 + 480 + 180 + 240 + 180 off the monthly norm.
        assertMinutes(10_400 - 1_560.0, month.target)
        val factor = (10_400 - 1_560.0) / (23 * 480 - 1_560)
        assertEquals(listOf(0.0, 0.0, 300.0, 240.0, 300.0, 480.0).map { (it * factor).roundToInt() }, listOf(1, 2, 3, 6, 7, 8).map { month.days[it - 1].target.roundToInt() })
        assertFalse(month.verified)
    }

    @Test
    fun year2027_isAnEstimate_onThe2026Rules() {
        val april = calculator.month(YearMonth.of(2027, 4), emptyMap(), beforeAll)
        assertFalse(april.verified)
        assertEquals(listOf(20, 21, 22, 25, 26, 27, 28), april.days.filter { it.target == 0.0 && it.calendar != null }.map { it.date.dayOfMonth })
    }

    @Test
    fun withNoAnnualNorm_everyDayIsTheDailyOne() {
        val month = month(with = HoursCalculator(HoursSettings(annualMinutes = 0)))
        assertMinutes(23 * 480.0, month.target)
    }
}
