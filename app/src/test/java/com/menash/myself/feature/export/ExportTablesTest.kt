package com.menash.myself.feature.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.export.ExportCell
import com.menash.myself.core.export.ExportSheet
import com.menash.myself.feature.export.ExportTablesTestHelper.asset
import com.menash.myself.feature.export.ExportTablesTestHelper.charges
import com.menash.myself.feature.export.ExportTablesTestHelper.empty
import com.menash.myself.feature.export.ExportTablesTestHelper.filled
import com.menash.myself.feature.export.ExportTablesTestHelper.income
import com.menash.myself.feature.export.ExportTablesTestHelper.lessons
import com.menash.myself.feature.export.ExportTablesTestHelper.line
import com.menash.myself.feature.export.ExportTablesTestHelper.pension
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.domain.AssetKind
import com.menash.myself.feature.money.domain.FundKind
import com.menash.myself.feature.money.domain.MoneyItems
import com.menash.myself.feature.money.domain.chargeYears
import com.menash.myself.feature.money.importer.RowStatus
import com.menash.myself.feature.money.importer.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExportTablesTest {

    @Test
    fun rule1_emptySheetsAreLeftOut_andAllEmptyIsAnEmptyList() {
        assertEquals(emptyList<ExportSheet>(), exportSheets(empty()))
        val onlyLessons = empty().copy(lessons = lessons())
        assertEquals(listOf("למידה"), exportSheets(onlyLessons).map { it.name })
    }

    @Test
    fun rule2_amountsDatesAndNumbers_neverThroughDouble() {
        val sheets = exportSheets(filled())
        val plan = sheets.single { it.name == "תכנון" }
        assertTrue(plan.rows[0][2] is ExportCell.Amount)
        assertTrue(plan.rows[2][2] is ExportCell.Number)
        assertEquals(ExportCell.Text("USD"), plan.rows[2][3])
        sheets.forEach { sheet ->
            sheet.rows.forEach { row ->
                row.forEach { cell ->
                    if (cell is ExportCell.Number) assertFalse(cell.value.toPlainString().contains('E'))
                }
            }
        }
        assertEquals(ExportCell.Text("2026-12"), sheets.single { it.name == "תנועות" }.rows[0][1])
        assertTrue(sheets.single { it.name == "חובות" }.rows[0][2] is ExportCell.Date)
        assertTrue(sheets.single { it.name == "טעינות רכב" }.rows[0][3] is ExportCell.Number)
    }

    @Test
    fun rule7_newestFirstWhereAsked_chargesFollowTheChargingScreen_restStayStored() {
        val sheets = exportSheets(filled())
        val txDates = sheets.single { it.name == "תנועות" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(txDates.sortedDescending(), txDates)
        val donationDates = sheets.single { it.name == "תרומות" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(donationDates.sortedDescending(), donationDates)
        val closed = sheets.single { it.name == "חודשים סגורים" }.rows.map { (it[0] as ExportCell.Text).value }
        assertEquals(listOf("2026-11", "2026-10"), closed)
        val hourDates = sheets.single { it.name == "שעות עבודה" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(hourDates.sortedDescending(), hourDates)
        val lessonDates = sheets.single { it.name == "למידה" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(lessonDates.sortedDescending(), lessonDates)
        val chargeDates = sheets.single { it.name == "טעינות רכב" }.rows.map { it[1] }
        val screen = chargeYears(charges()).flatMap { year -> year.charges.map { charge -> charge.date?.let { ExportCell.Date(it) } } }
        assertEquals(screen, chargeDates)
        val planNames = sheets.single { it.name == "תכנון" }.rows.map { (it[1] as ExportCell.Text).value }
        assertEquals(listOf("משכורת של דנה", "שכירות דמו", "כלי דמו", "מזון דמו", "חגים דמו"), planNames)
    }

    @Test
    fun rule8_enumWordsMatchTheApp() {
        val sheets = exportSheets(filled())
        assertEquals("פעם בשנה", (sheets.single { it.name == "תכנון" }.rows[1][4] as ExportCell.Text).value)
        assertEquals("השתלמות", fundWord())
        assertEquals("Claude", lessonClaude())
        assertEquals("מחלה", sickWord())
        assertEquals("התחייבות", liabilityWord())
        assertEquals("כאל", calWord())
        assertEquals("גמל", gemelWord())
        assertEquals("בנק הפועלים", hapoalimWord())
        assertEquals("וואן זירו", oneZeroWord())
        assertEquals("השתלמות", learningDayWord())
        assertEquals("יום בחירה", choiceWord())
        assertEquals("היעדרות", absentWord())
        assertEquals("הכנסה", incomeStateWord())
        assertEquals("משכורת של דנה", incomeCategoryWord())
        assertEquals("לא נספר בתקציב", notCountedWord())
        assertEquals("ממתינה לחיוב", pendingWord())
    }

    private fun fundWord(): String {
        val fund = pension().copy(kind = FundKind.HISHTALMUT)
        val input = filled().copy(money = filled().money.copy(pensionFunds = listOf(fund), items = filled().money.items.copy(savings = emptyList()), assets = emptyList()))
        return (exportSheets(input).single { it.name == "חסכונות ונכסים" }.rows[0][0] as ExportCell.Text).value
    }

    private fun lessonClaude(): String {
        val lesson = lessons()[0].copy(source = LessonSource.CLAUDE)
        return (exportSheets(empty().copy(lessons = listOf(lesson))).single().rows[0][4] as ExportCell.Text).value
    }

    private fun sickWord(): String {
        val day = WorkDay(LocalDate.of(2026, 12, 2), DayType.SICK)
        val input = empty().copy(hours = HoursData(days = mapOf(day.date to day)))
        return (exportSheets(input).single().rows[0][1] as ExportCell.Text).value
    }

    private fun liabilityWord(): String {
        val asset = asset().copy(kind = AssetKind.LIABILITY)
        val input = empty().copy(money = MoneyData(assets = listOf(asset)))
        return (exportSheets(input).single().rows[0][0] as ExportCell.Text).value
    }

    private fun calWord(): String {
        val row = line("cal-1", LocalDate.of(2026, 12, 1), "CAL DEMO", Money(100), Source.CAL, "cal-0000")
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][5] as ExportCell.Text).value
    }

    private fun gemelWord(): String {
        val fund = pension().copy(kind = FundKind.GEMEL)
        val input = empty().copy(money = MoneyData(pensionFunds = listOf(fund)))
        return (exportSheets(input).single().rows[0][0] as ExportCell.Text).value
    }

    private fun hapoalimWord(): String {
        val row = line("hp-1", LocalDate.of(2026, 12, 1), "BANK DEMO", Money(100), Source.HAPOALIM, "hapoalim")
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][5] as ExportCell.Text).value
    }

    private fun oneZeroWord(): String {
        val row = line("oz-1", LocalDate.of(2026, 12, 1), "ZERO DEMO", Money(100), Source.ONE_ZERO, "onezero-ILS")
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][5] as ExportCell.Text).value
    }

    private fun dayWord(type: DayType): String {
        val day = WorkDay(LocalDate.of(2026, 12, 3), type)
        return (exportSheets(empty().copy(hours = HoursData(days = mapOf(day.date to day)))).single().rows[0][1] as ExportCell.Text).value
    }

    private fun learningDayWord() = dayWord(DayType.LEARNING)
    private fun choiceWord() = dayWord(DayType.CHOICE)
    private fun absentWord() = dayWord(DayType.ABSENT)

    private fun incomeStateWord(): String {
        val row = line("inc-line", LocalDate.of(2026, 12, 5), "SALARY DEMO", Money(-100_00), Source.HAPOALIM, "hapoalim", categoryId = "inc-dana")
        val input = empty().copy(
            money = MoneyData(items = MoneyItems(incomes = listOf(income()))),
            transactions = listOf(row),
        )
        return (exportSheets(input).single { it.name == "תנועות" }.rows[0][6] as ExportCell.Text).value
    }

    private fun incomeCategoryWord(): String {
        val row = line("inc-line", LocalDate.of(2026, 12, 5), "SALARY DEMO", Money(-100_00), Source.HAPOALIM, "hapoalim", categoryId = "inc-dana")
        val input = empty().copy(
            money = MoneyData(items = MoneyItems(incomes = listOf(income()))),
            transactions = listOf(row),
        )
        return (exportSheets(input).single { it.name == "תנועות" }.rows[0][4] as ExportCell.Text).value
    }

    private fun notCountedWord(): String {
        val row = line("trade-1", LocalDate.of(2026, 12, 6), "ניירות ערך דמו", Money(50_00), Source.ONE_ZERO, "onezero-ILS")
            .let { it.copy(row = it.row.copy(operation = "ניירות ערך")) }
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][6] as ExportCell.Text).value
    }

    private fun pendingWord(): String {
        val row = line("pend-1", LocalDate.of(2026, 12, 7), "PENDING DEMO", Money(30_00), status = RowStatus.PENDING)
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][6] as ExportCell.Text).value
    }
}
