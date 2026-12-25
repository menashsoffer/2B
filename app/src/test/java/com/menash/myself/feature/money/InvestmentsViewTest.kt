package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.InvestmentData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/** Made-up numbers from [MoneySamples] only. */
class InvestmentsViewTest {
    private val full = InvestmentData(MoneySamples.trades, MoneySamples.investFlows, MoneySamples.investEvents, MoneySamples.chomeshPayments, MoneySamples.investQuote)

    @Test fun nothingStored_noView() = assertNull(buildInvestmentsView(InvestmentData()))

    @Test fun fullView() {
        val v = buildInvestmentsView(full)!!
        // 10 × 44.12 $ + 123.45 $ cash = 564.65 $ × 3.4
        assertEquals(Money(191_981), v.returns!!.valueIls)
        assertEquals(Money(1_700_000), v.returns!!.depositedIls)
        assertEquals(1, v.closedTrades)
        // SPY has no current price in the sample quote, so it is left out.
        assertTrue(v.benchmarks.isEmpty())
        assertEquals(Money(15_000), v.chomesh.paid)
        assertEquals(v.returns!!.valueIls, investmentsWorth(full))
    }

    @Test fun benchmarkNeedsAPriceForEveryFlow() {
        val quote = MoneySamples.investQuote.copy(prices = MoneySamples.investQuote.prices + ("SPY" to BigDecimal("600")))
        assertTrue(buildInvestmentsView(full.copy(quote = quote))!!.benchmarks.isEmpty())
        val both = quote.copy(benchmarkPrices = mapOf("SPY" to full.flows.associate { it.date to BigDecimal("500") }))
        val row = buildInvestmentsView(full.copy(quote = both))!!.benchmarks.single()
        assertEquals("SPY", row.symbol)
        assertNotNull(row.result.percentIls)
    }

    @Test fun aMissingPrice_noReturns() {
        val v = buildInvestmentsView(full.copy(quote = MoneySamples.investQuote.copy(prices = emptyMap())))!!
        assertNull(v.returns)
        assertEquals(setOf("ETF1"), v.open!!.missingPrices)
    }
}
