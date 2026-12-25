package com.menash.myself.feature.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.export.ExportCell
import com.menash.myself.core.export.ExportSheet
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.MonthLine
import com.menash.myself.feature.money.importer.StoredTransaction
import com.menash.myself.feature.money.importer.monthLines
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

data class ExportInput(
    val money: MoneyData,
    val transactions: List<StoredTransaction>,
    val memory: ImportMemory,
    val hours: HoursData,
    val lessons: List<Lesson>,
    val today: LocalDate,
)

fun exportSheets(input: ExportInput): List<ExportSheet> = listOfNotNull(
    transactionsSheet(input),
    planSheet(input),
    installmentsSheet(input),
    debtsSheet(input),
    bankAccountsSheet(input),
    savingsSheet(input),
    tradesSheet(input),
    cashFlowsSheet(input),
    accountEventsSheet(input),
    chomeshPaymentsSheet(input),
    donationsSheet(input),
    closedMonthsSheet(input),
    chargesSheet(input),
    hoursSheet(input),
    learningSheet(input),
).filter { it.rows.isNotEmpty() }

internal fun text(value: String): ExportCell.Text = ExportCell.Text(value)

internal fun textOrNull(value: String?): ExportCell.Text? = value?.takeIf { it.isNotEmpty() }?.let(::text)

internal fun amount(value: Money): ExportCell.Amount = ExportCell.Amount(value)

internal fun date(value: LocalDate): ExportCell.Date = ExportCell.Date(value)

internal fun number(value: BigDecimal): ExportCell.Number = ExportCell.Number(value)

internal fun number(value: Int): ExportCell.Number = ExportCell.Number(BigDecimal(value))

internal fun monthText(month: YearMonth): ExportCell.Text = text(month.toString())

internal fun sheet(name: String, header: List<String>, rows: List<List<ExportCell?>>): ExportSheet? =
    if (rows.isEmpty()) null else ExportSheet(name, header, rows)

private val transactionHeader = listOf("תאריך", "חודש חיוב", "שם", "סכום", "קטגוריה", "מקור", "מצב")

private fun transactionsSheet(input: ExportInput): ExportSheet? {
    val lines = transactionLines(input)
    val rows = lines.map { line ->
        val row = line.row
        listOf(
            date(row.date),
            monthText(row.billingMonth),
            text(input.memory.displayName(row.description)),
            row.charge?.let(::amount),
            categoryCell(line, input),
            text(sourceWord(row.source)),
            lineStateWord(line)?.let(::text),
        )
    }
    return sheet("תנועות", transactionHeader, rows)
}

/** Same lines and category ids as the transactions screen, then newest first across months. */
internal fun transactionLines(input: ExportInput): List<MonthLine> {
    val incomeIds = input.money.items.incomes.map { it.id }.toSet()
    return input.transactions.map { it.row.billingMonth }.distinct().flatMap { month ->
        monthLines(input.transactions, month, input.memory, input.money.categories, incomeIds).lines
    }.sortedWith(compareByDescending<MonthLine> { it.row.date }.thenBy { it.row.description })
}

private fun categoryCell(line: MonthLine, input: ExportInput): ExportCell.Text? {
    if (line.income) {
        val incomeId = line.incomeId ?: return null
        return input.money.items.incomes.firstOrNull { it.id == incomeId }?.name?.let(::text)
    }
    val id = line.categoryId ?: return null
    return input.money.categories.firstOrNull { it.id == id }?.name?.let(::text)
}
