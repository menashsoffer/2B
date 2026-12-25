package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** Made-up numbers only: the repository is public. */
class InvestmentsTest {
    private val d = LocalDate.of(2026, 1, 10)
    private fun bd(s: String) = BigDecimal(s)
    private fun usd(dollars: String) = Usd.of(bd(dollars))
    private fun closed(id: String, buy: String, sell: String, fees: String = "0", sellFees: String = "0", tax: Long = 0, rate: String = "3.5") =
        Trade(id, "AAA", TradeKind.TRADING, d, usd(buy), bd("10"), usd(fees),
            sale = Trade.Sale(d.plusDays(5), usd(sell), usd(sellFees), Money(tax), bd(rate)))

    @Test fun profitColumns_matchTheSheet() {
        val t = closed("a", "1000", "1200", fees = "5", sellFees = "3", tax = 15_000, rate = "3.5")
        assertEquals(usd("200"), t.grossProfit())
        assertEquals(usd("192"), t.netProfit())
        // 192 $ × 3.5 = 672 ₪, minus 150 ₪ tax
        assertEquals(Money(52_200), t.afterTaxIls())
    }

    @Test fun aLoss_isConvertedWithoutTax() {
        val t = closed("a", "1000", "900", tax = 99_999, rate = "4")
        assertEquals(Money(-40_000), t.afterTaxIls())
    }

    @Test fun openTrade_hasNoProfit() {
        val t = Trade("o", "BBB", TradeKind.LONG_TERM, d, usd("500"), bd("5"))
        assertTrue(t.isOpen); assertNull(t.netProfit()); assertNull(t.afterTaxIls())
        assertEquals(0, bd("100").compareTo(t.averagePrice))
    }

    @Test fun openPortfolio_weightsAllOpenTrades_andListsMissingPrices() {
        val trades = listOf(
            Trade("1", "AAA", TradeKind.LONG_TERM, d, usd("1000"), bd("10")),
            Trade("2", "BBB", TradeKind.LONG_TERM, d, usd("1000"), bd("10")),
            Trade("3", "CCC", TradeKind.TRADING, d, usd("100"), bd("1")),
            closed("4", "1000", "1100"),
        )
        val p = openPortfolio(trades, mapOf("AAA" to bd("150"), "BBB" to bd("50")))
        assertEquals(usd("2000"), p.value)
        assertEquals(setOf("CCC"), p.missingPrices)
        val a = p.positions.first { it.trade.id == "1" }
        assertEquals(usd("500"), a.profit)
        assertEquals(0, bd("0.75").compareTo(a.weight))
        assertEquals(0, bd("0.5").compareTo(a.profitPercent))
        // (150 − 100) × 25% / 150
        assertEquals(0, bd("0.08333333333333333").compareTo(a.requiredDrop.setScale(17, java.math.RoundingMode.HALF_UP)))
    }

    @Test fun tradeStats_summary() {
        val trades = listOf(closed("a", "1000", "1300"), closed("b", "1000", "1100"), closed("c", "1000", "900"),
            Trade("o", "X", TradeKind.TRADING, d, usd("10"), bd("1"), buyFees = usd("1")))
        val s = tradeStats(trades)
        assertEquals(2, s.wins); assertEquals(1, s.losses)
        assertEquals(usd("300"), s.totalNet); assertEquals(usd("100"), s.totalLosses)
        assertEquals(usd("200"), s.averageWin); assertEquals(usd("-100"), s.averageLoss)
        assertEquals(usd("300"), s.best); assertEquals(usd("-100"), s.worst)
        assertEquals(0, bd("4").compareTo(s.profitFactor)); assertEquals(usd("1"), s.buyFees)
    }

    @Test fun tradeStats_noLoss_hasNoProfitFactor() {
        assertNull(tradeStats(listOf(closed("a", "1", "2"))).profitFactor)
    }

    @Test fun chomesh_realizedBase_likeTheSheet() {
        val trades = listOf(closed("a", "1000", "1200", tax = 10_000, rate = "3.5"), closed("b", "1000", "900", rate = "3.5"))
        // a: 700 − 100 = 600 ₪; b: −350 ₪; trades total 250 ₪ → 50 ₪
        val events = listOf(
            AccountEvent("e", d, AccountEventKind.TAX_CREDIT, Money(10_000)),
            AccountEvent("e", d, AccountEventKind.DIVIDEND, Money(20_000), "SPY"),
            AccountEvent("e", d, AccountEventKind.DIVIDEND_TAX, Money(-5_000), "SPY"),
            AccountEvent("e", d, AccountEventKind.SUBSCRIPTION_FEE, Money(-8_900)),
        )
        val c = investmentChomesh(trades, events, listOf(ChomeshPayment("p", d, Money(10_000))))
        assertEquals(Money(5_000), c.fromTrades)
        assertEquals(Money(2_000), c.fromTaxCredits)
        assertEquals(Money(3_000), c.fromDividends)
        assertEquals(Money.ZERO, c.fromFees)
        assertEquals(Money(10_000), c.owed)
        assertEquals(Money.ZERO, c.balance)
    }

    @Test fun chomesh_canDeductFees_andShowsCredit() {
        val events = listOf(AccountEvent("e", d, AccountEventKind.SUBSCRIPTION_FEE, Money(-10_000)), AccountEvent("e", d, AccountEventKind.INTEREST, Money(-500)))
        val c = investmentChomesh(emptyList(), events, listOf(ChomeshPayment("p", d, Money(1_000))), deductFees = true)
        assertEquals(Money(-2_100), c.fromFees)
        assertEquals(Money(-3_100), c.balance)
    }

    @Test fun portfolioReturn_splitsTheCurrencyEffect() {
        // Deposited 3,600 ₪ = 1,000 $ at 3.6; withdrew 350 ₪ = 100 $ at 3.5. Now 1,000 $ at 3.0.
        val flows = listOf(CashFlow("f1", d, Money(360_000), usd("1000")), CashFlow("f2", d.plusDays(30), Money(-35_000), usd("-100")))
        val r = portfolioReturn(flows, usd("1000"), bd("3.0"))
        assertEquals(Money(325_000), r.depositedIls)
        assertEquals(Money(300_000), r.valueIls)
        assertEquals(Money(-25_000), r.profitIls)
        assertEquals(usd("100"), r.profitUsd)
        assertEquals(Money(-55_000), r.currencyEffect)
        assertTrue(r.percentIls!! < BigDecimal.ZERO && r.percentUsd!! > BigDecimal.ZERO)
        assertEquals(Money.ZERO, taxIfSoldToday(r))
    }

    @Test fun benchmark_countsEveryFlow_includingWithdrawals() {
        val flows = listOf(CashFlow("f1", d, Money(350_000), usd("1000")), CashFlow("f2", d.plusDays(1), Money(-70_000), usd("-200")))
        val prices = mapOf(d to bd("100"), d.plusDays(1) to bd("200"))
        // 10 units − 1 unit = 9 units × 300
        assertEquals(usd("2700"), benchmarkValue(flows, { prices[it] }, bd("300")))
        assertNull(benchmarkValue(flows, { if (it == d) bd("100") else null }, bd("300")))
    }

    @Test fun saleCheck_matchesTheSheet_andALossPaysNoTax() {
        val gain = saleCheck(bd("400"), bd("600"))
        assertEquals(0, bd("550").compareTo(gain.cashAfterTax))
        assertEquals(0, bd("50").divide(bd("600"), java.math.MathContext.DECIMAL64).compareTo(gain.requiredDrop))
        val loss = saleCheck(bd("600"), bd("400"))
        assertEquals(0, bd("400").compareTo(loss.cashAfterTax))
        assertEquals(0, BigDecimal.ZERO.compareTo(loss.requiredDrop))
    }

    @Test(expected = IllegalArgumentException::class) fun cashFlow_signsMustAgree() {
        CashFlow("f1", d, Money(100), usd("-1"))
    }
}
