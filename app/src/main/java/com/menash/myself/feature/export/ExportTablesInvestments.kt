package com.menash.myself.feature.export

import com.menash.myself.core.export.ExportCell
import com.menash.myself.core.export.ExportSheet
import com.menash.myself.feature.money.domain.AccountEvent
import com.menash.myself.feature.money.domain.CashFlow
import com.menash.myself.feature.money.domain.ChomeshPayment
import com.menash.myself.feature.money.domain.Trade
import com.menash.myself.feature.money.domain.Usd
import com.menash.myself.feature.money.domain.afterTaxIls
import com.menash.myself.feature.money.domain.netProfit

private val tradeHeader = listOf(
    "סימול", "סוג", "תאריך קנייה", "כמות", "עלות בדולרים", "עמלת קנייה בדולרים",
    "תאריך מכירה", "תמורה בדולרים", "עמלת מכירה בדולרים", "מס בשקלים", "שער דולר במכירה",
    "רווח נטו בדולרים", "רווח אחרי מס בשקלים", "סטופ לוס", "סיבה",
)
private val flowHeader = listOf("תאריך", "סכום בשקלים", "סכום בדולרים")
private val eventHeader = listOf("תאריך", "סוג", "סכום בשקלים", "סימול")
private val chomeshHeader = listOf("תאריך", "סכום")

internal fun tradesSheet(input: ExportInput): ExportSheet? = sheet(
    "עסקאות",
    tradeHeader,
    input.money.investments.trades.sortedWith(compareByDescending<Trade> { it.buyDate }.thenBy { it.id }).map(::tradeRow),
)

internal fun cashFlowsSheet(input: ExportInput): ExportSheet? = sheet(
    "הפקדות ומשיכות",
    flowHeader,
    input.money.investments.flows.sortedWith(compareByDescending<CashFlow> { it.date }.thenBy { it.id }).map { flow ->
        listOf(date(flow.date), amount(flow.ils), usd(flow.usd))
    },
)

internal fun accountEventsSheet(input: ExportInput): ExportSheet? = sheet(
    "תנועות בחשבון ההשקעות",
    eventHeader,
    input.money.investments.events.sortedWith(compareByDescending<AccountEvent> { it.date }.thenBy { it.id }).map { event ->
        listOf(date(event.date), text(accountEventKindWord(event.kind)), amount(event.ils), textOrNull(event.symbol))
    },
)

internal fun chomeshPaymentsSheet(input: ExportInput): ExportSheet? = sheet(
    "תשלומי חומש",
    chomeshHeader,
    input.money.investments.payments.sortedWith(compareByDescending<ChomeshPayment> { it.date }.thenBy { it.id }).map { payment ->
        listOf(date(payment.date), amount(payment.amount))
    },
)

private fun tradeRow(trade: Trade): List<ExportCell?> {
    val sale = trade.sale
    return listOf(
        text(trade.symbol),
        text(tradeKindWord(trade.kind)),
        date(trade.buyDate),
        number(trade.quantity),
        usd(trade.buyCost),
        usd(trade.buyFees),
        sale?.date?.let(::date),
        sale?.proceeds?.let(::usd),
        sale?.fees?.let(::usd),
        sale?.taxIls?.let(::amount),
        sale?.usdIlsAtSale?.let(::number),
        trade.netProfit()?.let(::usd),
        trade.afterTaxIls()?.let(::amount),
        trade.stopLoss?.let(::number),
        textOrNull(trade.reason),
    )
}

private fun usd(value: Usd): ExportCell.Number = number(value.dollars)
