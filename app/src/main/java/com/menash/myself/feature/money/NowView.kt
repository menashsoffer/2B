package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.feature.money.domain.Debt
import com.menash.myself.feature.money.domain.NowStatus
import com.menash.myself.feature.money.domain.nowStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What is still to come this month by the plan: planned minus what was already imported, never below zero, per row. */
data class MonthLeft(val incomeLeft: Money, val outLeft: Money)

/** Rows whose money leaves the account during the month: spending, debt payments and saving deposits. */
private val outgoing = setOf(
    MonthRowKind.FIXED, MonthRowKind.CURRENT, MonthRowKind.PERIODIC, MonthRowKind.INSTALLMENTS, MonthRowKind.DEBTS, MonthRowKind.SAVINGS,
)

fun monthLeft(view: MonthView.Planned): MonthLeft {
    fun left(row: MonthRow): Long = maxOf(0L, Math.subtractExact(row.total.agorot, row.actual?.agorot ?: 0L))
    val income = view.rows.filter { it.kind == MonthRowKind.INCOME }.sumOf(::left)
    val out = view.rows.filter { it.kind in outgoing }.fold(0L) { sum, row -> Math.addExact(sum, left(row)) }
    return MonthLeft(Money(income), Money(out))
}

/**
 * The "עכשיו" card and screen. [status] is null while no account is stored; the screen then invites to add one.
 * [daysOld] counts from the oldest balance, so a stale reading is visible. [leftForCurrent] repeats the month headline.
 */
data class NowView(
    val accounts: List<BankAccount>,
    val status: NowStatus?,
    val daysOld: Long?,
    val leftForCurrent: Money?,
)

fun buildNowView(accounts: List<BankAccount>, debts: List<Debt>, month: MonthView?, today: LocalDate): NowView {
    val planned = month as? MonthView.Planned
    val left = planned?.let(::monthLeft)
    val status = nowStatus(accounts, debts, left?.incomeLeft, left?.outLeft)
    return NowView(
        accounts = accounts.sortedBy { it.name },
        status = status,
        daysOld = status?.let { ChronoUnit.DAYS.between(it.oldestAsOf, today).coerceAtLeast(0) },
        leftForCurrent = (planned?.status as? MonthStatus.Open)?.leftForCurrent,
    )
}
