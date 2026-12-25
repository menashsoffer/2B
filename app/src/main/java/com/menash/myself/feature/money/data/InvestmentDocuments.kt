package com.menash.myself.feature.money.data

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.AccountEvent
import com.menash.myself.feature.money.domain.AccountEventKind
import com.menash.myself.feature.money.domain.CashFlow
import com.menash.myself.feature.money.domain.ChomeshPayment
import com.menash.myself.feature.money.domain.InvestmentQuote
import com.menash.myself.feature.money.domain.Trade
import com.menash.myself.feature.money.domain.TradeKind
import com.menash.myself.feature.money.domain.Usd
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Investment documents (docs/money/INVESTMENTS.md). Collections: investTrades, investFlows, investEvents,
 * chomeshPayments, and investQuote/quote. Dollars are cents, shekels are agorot, prices, quantities and rates are
 * plain text so nothing is rounded on the way.
 */
internal object InvestmentDocuments {
    const val TRADES = "investTrades"
    const val FLOWS = "investFlows"
    const val EVENTS = "investEvents"
    const val CHOMESH_PAYMENTS = "chomeshPayments"
    const val QUOTE = "investQuote"

    fun encode(t: Trade): Map<String, Any> = buildMap {
        put("symbol", t.symbol)
        put("kind", t.kind.name)
        put("buyDate", t.buyDate.toString())
        put("buyCostCents", t.buyCost.cents)
        put("buyFeesCents", t.buyFees.cents)
        put("quantity", t.quantity.toPlainString())
        if (t.reason.isNotBlank()) put("reason", t.reason)
        t.stopLoss?.let { put("stopLoss", it.toPlainString()) }
        t.sale?.let { s ->
            put("saleDate", s.date.toString())
            put("saleProceedsCents", s.proceeds.cents)
            put("saleFeesCents", s.fees.cents)
            put("taxIls", s.taxIls.agorot)
            put("usdIlsAtSale", s.usdIlsAtSale.toPlainString())
        }
    }

    fun trade(id: String, doc: MoneyDoc): Trade = Trade(
        id = id,
        symbol = doc.string("symbol"),
        kind = doc.enumOrNull("kind", TradeKind.entries) ?: TradeKind.TRADING,
        buyDate = LocalDate.parse(doc.string("buyDate")),
        buyCost = Usd(doc.long("buyCostCents")),
        quantity = BigDecimal(doc.string("quantity")),
        buyFees = Usd(doc.longOrNull("buyFeesCents") ?: 0),
        reason = doc.stringOrNull("reason").orEmpty(),
        stopLoss = doc.stringOrNull("stopLoss")?.let(::BigDecimal),
        sale = doc.stringOrNull("saleDate")?.let { date ->
            Trade.Sale(
                date = LocalDate.parse(date),
                proceeds = Usd(doc.long("saleProceedsCents")),
                fees = Usd(doc.longOrNull("saleFeesCents") ?: 0),
                taxIls = Money(doc.longOrNull("taxIls") ?: 0),
                usdIlsAtSale = BigDecimal(doc.string("usdIlsAtSale")),
            )
        },
    )

    fun encode(f: CashFlow): Map<String, Any> = mapOf("date" to f.date.toString(), "ils" to f.ils.agorot, "usdCents" to f.usd.cents)

    fun flow(doc: MoneyDoc): CashFlow = CashFlow(LocalDate.parse(doc.string("date")), doc.money("ils"), Usd(doc.long("usdCents")))

    fun encode(e: AccountEvent): Map<String, Any> = buildMap {
        put("date", e.date.toString()); put("kind", e.kind.name); put("ils", e.ils.agorot)
        e.symbol?.let { put("symbol", it) }
    }

    fun event(doc: MoneyDoc): AccountEvent = AccountEvent(
        LocalDate.parse(doc.string("date")),
        requireNotNull(doc.enumOrNull("kind", AccountEventKind.entries)) { "Unknown event kind" },
        doc.money("ils"), doc.stringOrNull("symbol"),
    )

    fun encode(p: ChomeshPayment): Map<String, Any> = mapOf("date" to p.date.toString(), "amount" to p.amount.agorot)

    fun payment(doc: MoneyDoc): ChomeshPayment = ChomeshPayment(LocalDate.parse(doc.string("date")), doc.money("amount"))

    fun encode(q: InvestmentQuote): Map<String, Any> = mapOf(
        "asOf" to q.asOf.toString(),
        "prices" to q.prices.mapValues { it.value.toPlainString() },
        "cashCents" to q.cashUsd.cents,
        "usdIls" to q.usdIls.toPlainString(),
        "benchmarks" to q.benchmarkPrices.mapValues { (_, byDate) -> byDate.entries.associate { it.key.toString() to it.value.toPlainString() } },
    )

    fun quote(doc: MoneyDoc, raw: Map<String, Any?>): InvestmentQuote = InvestmentQuote(
        asOf = LocalDate.parse(doc.string("asOf")),
        prices = (raw["prices"] as? Map<*, *>).orEmpty().entries.associate { it.key as String to BigDecimal(it.value as String) },
        cashUsd = Usd(doc.longOrNull("cashCents") ?: 0),
        usdIls = BigDecimal(doc.string("usdIls")),
        benchmarkPrices = (raw["benchmarks"] as? Map<*, *>).orEmpty().entries.associate { (symbol, byDate) ->
            symbol as String to (byDate as Map<*, *>).entries.associate { LocalDate.parse(it.key as String) to BigDecimal(it.value as String) }
        },
    )
}
