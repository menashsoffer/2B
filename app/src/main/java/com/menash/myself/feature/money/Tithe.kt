package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.domain.ActualIncome
import com.menash.myself.feature.money.domain.AssetKind
import com.menash.myself.feature.money.domain.CharityBalance
import com.menash.myself.feature.money.domain.Donation
import com.menash.myself.feature.money.domain.Income
import com.menash.myself.feature.money.domain.InvestmentChomesh
import com.menash.myself.feature.money.domain.investmentChomesh
import com.menash.myself.feature.money.domain.TitheRate
import com.menash.myself.feature.money.domain.TitheSettings
import com.menash.myself.feature.money.domain.Transaction
import com.menash.myself.feature.money.domain.UnsubmittedDonations
import com.menash.myself.feature.money.domain.amountFor
import com.menash.myself.feature.money.domain.charityBalance
import com.menash.myself.feature.money.domain.sumMoney
import com.menash.myself.feature.money.domain.unsubmittedThisYear
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.ImportedIncome
import com.menash.myself.feature.money.importer.StoredTransaction
import com.menash.myself.feature.money.importer.importedIncome
import com.menash.myself.feature.money.importer.portfolioDeposits
import com.menash.myself.feature.money.importer.toTransactions
import java.time.temporal.ChronoUnit
import java.time.YearMonth

/**
 * The portfolio's part. With investment rows stored it is the realized chomesh ([realized]): owed minus paid.
 * Without them it is the old count, 20% of the asset's value minus deposits (negative while at a loss).
 */
data class PortfolioPart(val value: Money, val deposits: Money, val owed: Money, val realized: InvestmentChomesh? = null)

/** One maaser or chomesh source in one month. [actual] is false when no imported line was linked to it. */
data class TitheSource(val income: Income, val net: Money, val actual: Boolean)

data class TitheMonth(
    val month: YearMonth,
    val sources: List<TitheSource>,
    /** 10% or 20% of each source. */
    val owed: Money,
    val donated: Money,
    /** Imported income lines of the month not linked to a source yet. */
    val unlinkedLines: Int,
)

data class DonationMatch(val donation: Donation, val line: Transaction)

/**
 * The maaser and chomesh balance. [balance] is signed: positive is still owed, negative is donated ahead.
 * Each source counts what came in that month when an imported line is linked to it, else its planned net.
 */
data class TitheView(
    val settings: TitheSettings,
    val month: YearMonth,
    /** Newest month first. */
    val months: List<TitheMonth>,
    val fromIncome: Money,
    val portfolio: PortfolioPart?,
    val donated: Money,
    val balance: Money,
    /** Income sources marked maaser or chomesh; zero means nothing is counted yet. */
    val countedIncomes: Int,
    /** Newest first; only donations from the start month on count. */
    val donations: List<Donation>,
    val unsubmitted: UnsubmittedDonations,
    val effectiveStart: YearMonth = settings.startMonth,
    val possibleDuplicates: List<DonationMatch> = emptyList(),
)

private fun signed(balance: CharityBalance): Money = when (balance) {
    is CharityBalance.Owed -> balance.amount
    is CharityBalance.Credit -> Money(-balance.amount.agorot)
    CharityBalance.Settled -> Money.ZERO
}

private fun titheMonth(month: YearMonth, rated: List<Income>, imported: ImportedIncome, donations: List<Donation>): TitheMonth {
    val sources = rated.mapNotNull { income ->
        val actual = imported.actual.filter { it.incomeId == income.id && it.month == month }
        when {
            actual.isNotEmpty() -> TitheSource(income, sumMoney(actual.map { it.net }), actual = true)
            else -> amountFor(income, month)?.let { TitheSource(income, it, actual = false) }
        }
    }
    val owed = signed(charityBalance(rated, sources.map { ActualIncome(it.income.id, month, it.net) }, Money.ZERO, Money.ZERO, emptyList()))
    val given = sumMoney(donations.filter { YearMonth.from(it.date) == month }.map { it.amount })
    return TitheMonth(month, sources, owed, given, imported.unlinked[month] ?: 0)
}

/** Null until the household sets a start month. [importedDeposits] are portfolio deposits found in imports since then. */
fun titheView(
    data: MoneyData,
    month: YearMonth,
    imported: ImportedIncome = ImportedIncome(emptyList(), emptyMap()),
    importedDeposits: Money = Money.ZERO,
    effectiveStart: YearMonth? = null,
    importedDonations: List<Transaction> = emptyList(),
): TitheView? {
    val settings = data.tithe ?: return null
    val start = effectiveStart ?: settings.startMonth
    val rated = data.items.incomes.filter { it.titheRate != TitheRate.NONE }
    val counted = data.donations.filter { !it.date.isBefore(start.atDay(1)) }.sortedByDescending { it.date }
    val manualCounted = counted.filter { it.matchedLineId == null }
    val importedCounted = importedDonations.filter { it.billingMonth in start..month }
    val months = generateSequence(start) { it.plusMonths(1) }.takeWhile { it <= month }
        .map { m -> titheMonth(m, rated, imported, manualCounted).let { it.copy(donated = it.donated + sumMoney(importedCounted.filter { line -> line.billingMonth == m }.map { line -> line.amount })) } }.toList().reversed()
    val fromIncome = sumMoney(months.map { it.owed })
    val realized = data.investments.takeUnless { it.isEmpty }?.let { investmentChomesh(it.trades, it.events, it.payments) }
    val portfolio = realized?.let { PortfolioPart(it.owed, it.paid, it.balance, it) } ?: data.assets.firstOrNull { it.id == settings.portfolioAssetId && it.kind == AssetKind.ASSET }?.let { asset ->
        val deposits = settings.depositsBefore + importedDeposits
        PortfolioPart(asset.balance, deposits, signed(charityBalance(emptyList(), emptyList(), asset.balance, deposits, emptyList())))
    }
    val donated = sumMoney(manualCounted.map { it.amount }) + sumMoney(importedCounted.map { it.amount })
    return TitheView(
        settings = settings,
        month = month,
        months = months,
        fromIncome = fromIncome,
        portfolio = portfolio,
        donated = donated,
        balance = settings.opening + fromIncome + (portfolio?.owed ?: Money.ZERO) - donated,
        countedIncomes = rated.size,
        donations = counted,
        unsubmitted = unsubmittedThisYear(data.donations, month.year),
        effectiveStart = start,
        possibleDuplicates = manualCounted.flatMap { donation -> importedCounted.filter { line ->
            line.amount == donation.amount && kotlin.math.abs(ChronoUnit.DAYS.between(line.date, donation.date)) <= 3
        }.map { DonationMatch(donation, it) } },
    )
}

/** The balance straight from the imported lines, as the maaser screen and the big picture both show it. */
fun titheFromImports(data: MoneyData, month: YearMonth, stored: List<StoredTransaction>, memory: ImportMemory): TitheView? {
    val settings = data.tithe ?: return null
    val start = effectiveTitheStart(settings, month, stored)
    val incomeIds = data.items.incomes.map { it.id }.toSet()
    val donationIds = data.categories.filter { it.isDonation }.map { it.id }.toSet()
    val donations = toTransactions(stored, memory).filter { it.categoryId in donationIds }
    return titheView(data, month, importedIncome(stored, memory, incomeIds), portfolioDeposits(stored, start, memory), start, donations)
}

/** The earliest import can move the start back; without imports a new count begins this month. */
fun effectiveTitheStart(settings: TitheSettings, current: YearMonth, stored: List<StoredTransaction>): YearMonth {
    if (!settings.fromFirstData) return settings.startMonth
    val first = stored.minOfOrNull { it.row.billingMonth } ?: return current
    return minOf(first, settings.startMonth)
}
