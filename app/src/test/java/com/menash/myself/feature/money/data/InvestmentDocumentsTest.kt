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
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** Made-up numbers only: the repository is public. */
class InvestmentDocumentsTest {
    private val d = LocalDate.of(2026, 3, 1)

    @Test fun tradesRoundTrip_openAndClosed() {
        val open = Trade("t1", "AAA", TradeKind.LONG_TERM, d, Usd(123_456), BigDecimal("12.34"), Usd(100), "reason", BigDecimal("9.5"))
        val closed = open.copy(id = "t2", kind = TradeKind.TRADING, reason = "", stopLoss = null,
            sale = Trade.Sale(d.plusDays(3), Usd(130_000), Usd(50), Money(4_321), BigDecimal("3.4567")))
        for (t in listOf(open, closed)) assertEquals(t, InvestmentDocuments.trade(t.id, MoneyDoc(InvestmentDocuments.encode(t))))
    }

    @Test fun flowsEventsPaymentsRoundTrip() {
        val f = CashFlow("f1", d, Money(-1_000_00), Usd(-290_00))
        assertEquals(f, InvestmentDocuments.flow("f1", MoneyDoc(InvestmentDocuments.encode(f))))
        val e = AccountEvent("e1", d, AccountEventKind.DIVIDEND_TAX, Money(-123), "SPY")
        assertEquals(e, InvestmentDocuments.event("e1", MoneyDoc(InvestmentDocuments.encode(e))))
        val p = ChomeshPayment("p1", d, Money(50_000))
        assertEquals(p, InvestmentDocuments.payment("p1", MoneyDoc(InvestmentDocuments.encode(p))))
    }

    @Test fun quoteRoundTrip() {
        val q = InvestmentQuote(d, mapOf("AAA" to BigDecimal("101.25")), Usd(5_000), BigDecimal("3.3"),
            mapOf("SPY" to mapOf(d to BigDecimal("500.5"))))
        val raw = InvestmentDocuments.encode(q)
        assertEquals(q, InvestmentDocuments.quote(InvestmentQuote.ID, raw))
    }
}
