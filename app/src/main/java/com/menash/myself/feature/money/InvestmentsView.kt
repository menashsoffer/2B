package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.InvestmentChomesh
import com.menash.myself.feature.money.domain.InvestmentData
import com.menash.myself.feature.money.domain.OpenPortfolio
import com.menash.myself.feature.money.domain.PortfolioReturn
import com.menash.myself.feature.money.domain.TradeStats
import com.menash.myself.feature.money.domain.benchmarkValue
import com.menash.myself.feature.money.domain.investmentChomesh
import com.menash.myself.feature.money.domain.openPortfolio
import com.menash.myself.feature.money.domain.portfolioReturn
import com.menash.myself.feature.money.domain.taxIfSoldToday
import com.menash.myself.feature.money.domain.tradeStats
import java.time.LocalDate

/** "What if every deposit and withdrawal had gone into [symbol]": same flows, same rate, same tax, so it compares. */
data class BenchmarkRow(val symbol: String, val result: PortfolioReturn, val taxIfSold: Money)

/**
 * The investments screen, all from stored rows. [returns] is null until a quote (prices, cash, rate) is stored;
 * a benchmark without a price for every flow is left out rather than shown partly.
 */
data class InvestmentsView(
    val asOf: LocalDate?,
    val open: OpenPortfolio?,
    val returns: PortfolioReturn?,
    val taxIfSold: Money?,
    val chomesh: InvestmentChomesh,
    val stats: TradeStats,
    val benchmarks: List<BenchmarkRow>,
    val closedTrades: Int,
)

fun buildInvestmentsView(data: InvestmentData): InvestmentsView? {
    if (data.isEmpty) return null
    val quote = data.quote
    val open = quote?.let { openPortfolio(data.trades, it.prices) }
    val returns = if (quote != null && open != null && open.missingPrices.isEmpty()) {
        portfolioReturn(data.flows, open.value + quote.cashUsd, quote.usdIls)
    } else null
    val benchmarks = quote?.let { q ->
        q.benchmarkPrices.mapNotNull { (symbol, byDate) ->
            val current = q.prices[symbol] ?: return@mapNotNull null
            benchmarkValue(data.flows, byDate::get, current)?.let { value ->
                val result = portfolioReturn(data.flows, value, q.usdIls)
                BenchmarkRow(symbol, result, taxIfSoldToday(result))
            }
        }
    }.orEmpty()
    return InvestmentsView(
        asOf = quote?.asOf,
        open = open,
        returns = returns,
        taxIfSold = returns?.let(::taxIfSoldToday),
        chomesh = investmentChomesh(data.trades, data.events, data.payments),
        stats = tradeStats(data.trades),
        benchmarks = benchmarks,
        closedTrades = data.trades.count { !it.isOpen },
    )
}

/** The portfolio in shekels at the stored rate, for the net worth; null without a complete quote. */
fun investmentsWorth(data: InvestmentData): Money? = buildInvestmentsView(data)?.returns?.valueIls
