package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

enum class RateSource { OVERDRAFT, CREDIT_BALANCE, DEBT }

/** [monthly] > 0 is a cost, < 0 is earned. [balance] is the amount the rate applies to, never negative. */
data class RateLine(
    val source: RateSource,
    val id: String,
    val name: String,
    val balance: Money,
    val annualPercent: BigDecimal,
    val monthly: Money,
)

data class NowStatus(
    val balance: Money,            // sum of account balances, signed
    val oldestAsOf: LocalDate,     // earliest asOf among the accounts
    val overdraft: Money,          // sum of max(0, -balance), never negative
    val creditLeft: Money,         // sum of max(0, creditLine + min(balance, 0))
    val overLimit: List<String>,   // ids of accounts where -balance > creditLine, in input order
    val expectedEnd: Money?,       // balance + incomeLeft - outLeft; null when either is null
    val rates: List<RateLine>,     // most expensive first (by monthly, descending), ties by name
    val monthlyInterest: Money,    // sum of rates[].monthly (earnings reduce it)
)

/** Null when [accounts] is empty. */
fun nowStatus(
    accounts: List<BankAccount>,
    debts: List<Debt>,
    incomeLeft: Money?,
    outLeft: Money?,
): NowStatus? {
    if (accounts.isEmpty()) return null
    require(incomeLeft == null || incomeLeft >= Money.ZERO) { "incomeLeft must not be negative" }
    require(outLeft == null || outLeft >= Money.ZERO) { "outLeft must not be negative" }

    val balance = sumMoney(accounts.map { it.balance })
    val oldestAsOf = accounts.minOf { it.asOf }
    val overdraft = sumMoney(accounts.map { overdraftOf(it.balance) })
    val creditLeft = sumMoney(accounts.map { creditLeftOf(it) })
    val overLimit = accounts.filter { overdraftOf(it.balance) > it.creditLine }.map { it.id }
    val expectedEnd = expectedEndOf(balance, incomeLeft, outLeft)
    val rates = (accounts.mapNotNull { accountRate(it) } + debts.mapNotNull { debtRate(it) })
        .sortedWith(compareByDescending<RateLine> { it.monthly.agorot }.thenBy { it.name })
    val monthlyInterest = sumMoney(rates.map { it.monthly })
    return NowStatus(
        balance, oldestAsOf, overdraft, creditLeft, overLimit, expectedEnd, rates, monthlyInterest,
    )
}

private fun overdraftOf(balance: Money): Money =
    if (balance.agorot < 0L) Money(Math.subtractExact(0L, balance.agorot)) else Money.ZERO

private fun creditLeftOf(account: BankAccount): Money {
    val drawn = if (account.balance < Money.ZERO) account.balance else Money.ZERO
    val left = Money(Math.addExact(account.creditLine.agorot, drawn.agorot))
    return if (left < Money.ZERO) Money.ZERO else left
}

private fun expectedEndOf(balance: Money, incomeLeft: Money?, outLeft: Money?): Money? {
    if (incomeLeft == null || outLeft == null) return null
    return Money(Math.subtractExact(Math.addExact(balance.agorot, incomeLeft.agorot), outLeft.agorot))
}

private fun accountRate(account: BankAccount): RateLine? = when {
    account.balance.agorot < 0L -> RateLine(
        RateSource.OVERDRAFT,
        account.id,
        account.name,
        overdraftOf(account.balance),
        account.overdraftRatePercent,
        monthlyCost(overdraftOf(account.balance), account.overdraftRatePercent),
    )
    account.balance.agorot > 0L && account.creditRatePercent > BigDecimal.ZERO -> RateLine(
        RateSource.CREDIT_BALANCE,
        account.id,
        account.name,
        account.balance,
        account.creditRatePercent,
        earned(monthlyCost(account.balance, account.creditRatePercent)),
    )
    else -> null
}

private fun debtRate(debt: Debt): RateLine? {
    if (debt.balance <= Money.ZERO) return null
    return RateLine(
        RateSource.DEBT,
        debt.id,
        debt.creditor,
        debt.balance,
        debt.annualInterestPercent,
        monthlyCost(debt.balance, debt.annualInterestPercent),
    )
}

/** amount × percent ÷ 100 ÷ 12, from agorot, rounded once HALF_UP. */
private fun monthlyCost(amount: Money, annualPercent: BigDecimal): Money = Money(
    BigDecimal.valueOf(amount.agorot)
        .multiply(annualPercent)
        .divide(PERCENT_AND_MONTHS, 0, RoundingMode.HALF_UP)
        .longValueExact(),
)

private fun earned(cost: Money): Money = Money(Math.subtractExact(0L, cost.agorot))

private val PERCENT_AND_MONTHS = BigDecimal(1200)
