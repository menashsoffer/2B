package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class NowViewTest {
    @Test
    fun rates_acceptAPercentSign_andEmptyIsZero() {
        assertEquals(BigDecimal.ZERO, parseRate(""))
        assertEquals(BigDecimal("6.25"), parseRate(" 6.25 % "))
        assertEquals(BigDecimal("1.2346"), parseRate("1.23456"))
        assertEquals(null, parseRate("-1"))
        assertEquals(null, parseRate("100.01"))
        assertEquals(BigDecimal("100"), parseRate("100"))
    }

    @Test
    fun monthLeft_isPlanMinusActual_perRow_neverBelowZero() {
        val month = buildMoneyMonth(MoneySamples.filled, MoneySamples.month, MoneySamples.today, null)
        val view = month.view as MonthView.Planned
        val left = monthLeft(view)
        // Nothing imported: everything planned is still to come.
        val income = view.rows.filter { it.kind == MonthRowKind.INCOME }.sumOf { it.total.agorot }
        val out = view.rows.filter { it.kind != MonthRowKind.INCOME }.sumOf { it.total.agorot }
        assertEquals(Money(income), left.incomeLeft)
        assertEquals(Money(out), left.outLeft)
        val overspent = view.copy(rows = view.rows.map { it.copy(actual = Money(it.total.agorot + 1)) })
        assertEquals(MonthLeft(Money.ZERO, Money.ZERO), monthLeft(overspent))
    }
}
