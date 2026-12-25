package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate

/**
 * The investment portfolio (a USD brokerage account), as Menash kept it in the "השקעות" sheet.
 * Amounts in dollars are [Usd] (cents); amounts in shekels are [Money] (agorot); rates and prices are BigDecimal.
 * Contract and the sheet formulas each function replaces: docs/money/INVESTMENTS.md.
 */
data class Usd(val cents: Long) : Comparable<Usd> {
    operator fun plus(other: Usd) = Usd(Math.addExact(cents, other.cents))
    operator fun minus(other: Usd) = Usd(Math.subtractExact(cents, other.cents))
    operator fun unaryMinus() = Usd(Math.negateExact(cents))
    override fun compareTo(other: Usd) = cents.compareTo(other.cents)
    val dollars: BigDecimal get() = BigDecimal.valueOf(cents, 2)

    /** Shekels at [usdIls] shekels per dollar: cents × rate = agorot. */
    fun toIls(usdIls: BigDecimal): Money = Money(BigDecimal.valueOf(cents).multiply(usdIls).setScale(0, RoundingMode.HALF_UP).longValueExact())

    companion object {
        val ZERO = Usd(0)
        fun of(dollars: BigDecimal) = Usd(dollars.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact())
    }
}

private fun sumUsd(values: Iterable<Usd>) = values.fold(Usd.ZERO, Usd::plus)
private val MC = MathContext.DECIMAL64

enum class TradeKind { TRADING, LONG_TERM }

/**
 * One buy, and its sale once sold. [buyCost] is price × quantity without fees. [taxIls] is the capital gains tax
 * the broker took on this sale, in shekels. [usdIlsAtSale] is the rate on the sale date (the sheet's Y column).
 */
data class Trade(
    val id: String,
    val symbol: String,
    val kind: TradeKind,
    val buyDate: LocalDate,
    val buyCost: Usd,
    val quantity: BigDecimal,
    val buyFees: Usd = Usd.ZERO,
    val reason: String = "",
    val stopLoss: BigDecimal? = null,
    val sale: Sale? = null,
) {
    data class Sale(
        val date: LocalDate, val proceeds: Usd, val fees: Usd = Usd.ZERO,
        val taxIls: Money = Money.ZERO, val usdIlsAtSale: BigDecimal,
    ) {
        init { require(proceeds > Usd.ZERO && fees >= Usd.ZERO && taxIls >= Money.ZERO && usdIlsAtSale.signum() > 0) }
    }

    init {
        requireId(id); require(symbol.isNotBlank())
        require(buyCost > Usd.ZERO && quantity.signum() > 0 && buyFees >= Usd.ZERO)
        sale?.let { require(!it.date.isBefore(buyDate)) { "Sale before buy: $id" } }
    }

    val isOpen get() = sale == null
    val averagePrice: BigDecimal get() = buyCost.dollars.divide(quantity, MC)
}

/** Sale − buy, before fees (sheet V). Null while open. */
fun Trade.grossProfit(): Usd? = sale?.let { it.proceeds - buyCost }

/** Sale − buy − both fees (sheet W). Null while open. */
fun Trade.netProfit(): Usd? = sale?.let { it.proceeds - buyCost - buyFees - it.fees }

/**
 * Profit after tax in shekels at the sale-date rate (sheet Y): a gain pays its tax, a loss is just converted
 * (its tax credit arrives later as an [AccountEventKind.TAX_CREDIT]). Null while open.
 */
fun Trade.afterTaxIls(): Money? {
    val sale = sale ?: return null
    val net = netProfit()!!.toIls(sale.usdIlsAtSale)
    return if (netProfit()!! > Usd.ZERO) net - sale.taxIls else net
}

/** A transfer into the account (positive) or out of it (negative), in both currencies as the bank did it. */
data class CashFlow(val id: String, val date: LocalDate, val ils: Money, val usd: Usd) {
    init { requireId(id); require(!ils.isZero() && ils.isPositive() == (usd > Usd.ZERO)) { "ILS and USD must have the same sign" } }
}

enum class AccountEventKind { SUBSCRIPTION_FEE, FEE_REFUND, INTEREST, DIVIDEND, DIVIDEND_TAX, TAX_CREDIT, TRADE_TAX }

/** A line in the account's own ledger (sheet AH:AJ), signed: money in is positive. */
data class AccountEvent(val id: String, val date: LocalDate, val kind: AccountEventKind, val ils: Money, val symbol: String? = null) {
    init { requireId(id) }
}

data class ChomeshPayment(val id: String, val date: LocalDate, val amount: Money) { init { requireId(id); require(amount.isPositive()) } }

// ---------- open positions ----------

data class OpenPosition(
    val trade: Trade, val price: BigDecimal, val value: Usd, val profit: Usd,
    val profitPercent: BigDecimal, val weight: BigDecimal, val requiredDrop: BigDecimal,
)

/**
 * Every open trade valued at [prices] (symbol → dollars). The weight is over ALL open trades (the sheet's SUMIF
 * stopped at row 38). [requiredDrop] is the fall that costs as much as selling now and paying [taxRate] (sheet L).
 * A trade without a price is left out and its symbol is listed in [OpenPortfolio.missingPrices].
 */
data class OpenPortfolio(val positions: List<OpenPosition>, val value: Usd, val cost: Usd, val missingPrices: Set<String>)

fun openPortfolio(trades: List<Trade>, prices: Map<String, BigDecimal>, taxRate: BigDecimal = CAPITAL_GAINS_TAX): OpenPortfolio {
    val open = trades.filter { it.isOpen }
    val priced = open.filter { prices[it.symbol.trim()] != null }
    val values = priced.associateWith { Usd.of(prices.getValue(it.symbol.trim()).multiply(it.quantity, MC)) }
    val total = sumUsd(values.values)
    val positions = priced.map { t ->
        val price = prices.getValue(t.symbol.trim())
        val value = values.getValue(t)
        OpenPosition(
            trade = t, price = price, value = value, profit = value - t.buyCost,
            profitPercent = price.subtract(t.averagePrice).divide(t.averagePrice, MC),
            weight = if (total.cents == 0L) BigDecimal.ZERO else BigDecimal.valueOf(value.cents).divide(BigDecimal.valueOf(total.cents), MC),
            requiredDrop = price.subtract(t.averagePrice).multiply(taxRate).divide(price, MC),
        )
    }
    return OpenPortfolio(positions, total, sumUsd(priced.map { it.buyCost }), open.map { it.symbol.trim() }.filter { prices[it] == null }.toSet())
}

// ---------- closed trades ----------

data class TradeStats(
    val wins: Int, val losses: Int, val totalNet: Usd, val totalLosses: Usd,
    val averageWin: Usd, val averageLoss: Usd, val best: Usd?, val worst: Usd?,
    val profitFactor: BigDecimal?, val buyFees: Usd, val sellFees: Usd, val taxIls: Money,
)

/** The sheet's AA:AB summary, over closed trades. Profit factor is null when there is no loss. */
fun tradeStats(trades: List<Trade>): TradeStats {
    val nets = trades.mapNotNull { it.netProfit() }
    val wins = nets.filter { it > Usd.ZERO }
    val losses = nets.filter { it < Usd.ZERO }
    val sumWins = sumUsd(wins)
    val sumLosses = -sumUsd(losses)
    return TradeStats(
        wins = wins.size, losses = losses.size, totalNet = sumUsd(nets), totalLosses = sumLosses,
        averageWin = if (wins.isEmpty()) Usd.ZERO else Usd(BigDecimal.valueOf(sumWins.cents).divide(BigDecimal(wins.size), 0, RoundingMode.HALF_UP).longValueExact()),
        averageLoss = if (losses.isEmpty()) Usd.ZERO else -Usd(BigDecimal.valueOf(sumLosses.cents).divide(BigDecimal(losses.size), 0, RoundingMode.HALF_UP).longValueExact()),
        best = nets.maxOrNull(), worst = nets.minOrNull(),
        profitFactor = if (sumLosses.cents == 0L) null else BigDecimal.valueOf(sumWins.cents).divide(BigDecimal.valueOf(sumLosses.cents), MC),
        buyFees = sumUsd(trades.map { it.buyFees }), sellFees = sumUsd(trades.mapNotNull { it.sale?.fees }),
        taxIls = sumMoney(trades.mapNotNull { it.sale?.taxIls }),
    )
}

// ---------- chomesh ----------

data class InvestmentChomesh(
    val fromTrades: Money, val fromTaxCredits: Money, val fromDividends: Money, val fromFees: Money,
    val owed: Money, val paid: Money,
) {
    /** Positive: still owed. Negative: paid ahead. */
    val balance: Money get() = owed - paid
}

/**
 * 20% of realized profit: after-tax profit of closed trades + tax credits + dividends net of their tax (sheet
 * AE35:AE42). With [deductFees], account fees, refunds of fees and interest reduce the base too (the sheet does not).
 * Each part is rounded to agorot on its own, as the sheet shows them; [owed] is their sum.
 */
fun investmentChomesh(
    trades: List<Trade>, events: List<AccountEvent>, payments: List<ChomeshPayment>, deductFees: Boolean = false,
): InvestmentChomesh {
    fun fifth(m: Money) = m / 5
    fun sumOf(vararg kinds: AccountEventKind) = sumMoney(events.filter { it.kind in kinds }.map { it.ils })
    val trades20 = fifth(sumMoney(trades.mapNotNull { it.afterTaxIls() }))
    val credits20 = fifth(sumOf(AccountEventKind.TAX_CREDIT))
    val dividends20 = fifth(sumOf(AccountEventKind.DIVIDEND, AccountEventKind.DIVIDEND_TAX))
    val fees20 = if (deductFees) fifth(sumOf(AccountEventKind.SUBSCRIPTION_FEE, AccountEventKind.FEE_REFUND, AccountEventKind.INTEREST)) else Money.ZERO
    return InvestmentChomesh(
        trades20, credits20, dividends20, fees20,
        owed = trades20 + credits20 + dividends20 + fees20, paid = sumMoney(payments.map { it.amount }),
    )
}

// ---------- returns ----------

data class PortfolioReturn(
    val depositedIls: Money, val depositedUsd: Usd, val valueUsd: Usd, val valueIls: Money,
    /** Value in shekels today − shekels deposited: what actually happened to the family's money. */
    val profitIls: Money,
    /** Dollar profit, converted at today's rate. */
    val profitUsd: Usd,
    /** profitIls − profitUsd in shekels: what the dollar's move did to the deposited principal. */
    val currencyEffect: Money,
) {
    val percentIls: BigDecimal? get() = ratio(profitIls.agorot, depositedIls.agorot)
    val percentUsd: BigDecimal? get() = ratio(profitUsd.cents, depositedUsd.cents)
    /** The part of [profitIls] that came from the investments themselves; the rest is [currencyEffect]. */
    val fromInvesting: Money get() = profitIls - currencyEffect
}

private fun ratio(a: Long, b: Long): BigDecimal? = if (b == 0L) null else BigDecimal.valueOf(a).divide(BigDecimal.valueOf(b), MC)

/** Return of [valueUsd] (positions + cash) against every deposit and withdrawal in [flows]. */
fun portfolioReturn(flows: List<CashFlow>, valueUsd: Usd, usdIls: BigDecimal): PortfolioReturn {
    val depIls = sumMoney(flows.map { it.ils })
    val depUsd = sumUsd(flows.map { it.usd })
    val valueIls = valueUsd.toIls(usdIls)
    val profitIls = valueIls - depIls
    val profitUsd = valueUsd - depUsd
    return PortfolioReturn(depIls, depUsd, valueUsd, valueIls, profitIls, profitUsd, profitIls - profitUsd.toIls(usdIls))
}

/**
 * What the account would be worth in dollars had every flow bought (or sold) [priceAtFlow] units of an index fund
 * on its date (sheet AL:AR, but over ALL flows; the sheet stopped at its 11th row). A flow without a price makes the
 * answer null: a partial comparison is not shown.
 */
fun benchmarkValue(flows: List<CashFlow>, priceAtFlow: (LocalDate) -> BigDecimal?, currentPrice: BigDecimal): Usd? {
    var units = BigDecimal.ZERO
    for (flow in flows) {
        val price = priceAtFlow(flow.date) ?: return null
        units = units.add(flow.usd.dollars.divide(price, MC))
    }
    return Usd.of(units.multiply(currentPrice, MC))
}

/** Tax a full sale today would pay: [taxRate] of a shekel profit; nothing on a loss. */
fun taxIfSoldToday(ret: PortfolioReturn, taxRate: BigDecimal = CAPITAL_GAINS_TAX): Money =
    if (ret.profitIls.isPositive()) Money(BigDecimal.valueOf(ret.profitIls.agorot).multiply(taxRate).setScale(0, RoundingMode.HALF_UP).longValueExact()) else Money.ZERO

// ---------- selling ----------

/**
 * Per share: cash left after selling at [price] and paying [taxRate] on the gain, and the fall in price that would
 * leave the same cash without selling (sheet AL40:AR43). A loss pays no tax here.
 */
data class SaleCheck(val cashAfterTax: BigDecimal, val requiredDrop: BigDecimal)

fun saleCheck(averagePrice: BigDecimal, price: BigDecimal, taxRate: BigDecimal = CAPITAL_GAINS_TAX): SaleCheck {
    require(price.signum() > 0 && averagePrice.signum() > 0)
    val gain = price.subtract(averagePrice).max(BigDecimal.ZERO)
    val cash = price.subtract(gain.multiply(taxRate))
    return SaleCheck(cash, price.subtract(cash).divide(price, MC))
}

val CAPITAL_GAINS_TAX: BigDecimal = BigDecimal("0.25")

/**
 * The prices, cash and dollar rate the account was valued at, as of [asOf] (from the sheet or typed in).
 * One document per household; it is replaced on every update.
 */
data class InvestmentQuote(
    val asOf: LocalDate, val prices: Map<String, BigDecimal>, val cashUsd: Usd, val usdIls: BigDecimal,
    /** Index fund prices on each flow date, per benchmark symbol (e.g. "SPY" → date → price). */
    val benchmarkPrices: Map<String, Map<LocalDate, BigDecimal>> = emptyMap(),
) {
    init { require(usdIls.signum() > 0 && prices.values.all { it.signum() > 0 }) }

    companion object { const val ID = "quote" }
}

/** Everything stored about the portfolio. Empty until the first update file is opened. */
data class InvestmentData(
    val trades: List<Trade> = emptyList(),
    val flows: List<CashFlow> = emptyList(),
    val events: List<AccountEvent> = emptyList(),
    val payments: List<ChomeshPayment> = emptyList(),
    val quote: InvestmentQuote? = null,
) {
    val isEmpty get() = trades.isEmpty() && flows.isEmpty() && events.isEmpty() && payments.isEmpty() && quote == null
}
