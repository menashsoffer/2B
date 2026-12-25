package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.MoneySamples
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class ChargingTest {
    private val charges = MoneySamples.charges

    @Test
    fun aCharge_isEnergyPlusParking_roundedOnce() {
        // 40.125 kWh × ₪1.05 = ₪42.13125
        assertEquals(Money(4_213), charges[0].energy)
        assertEquals(Money(5_413), charges[0].total)
    }

    @Test
    fun years_areNewestFirst_andUndatedChargesStayUndated() {
        val years = chargeYears(charges)
        assertEquals(listOf(2026, 2025), years.map { it.year })
        val year = years.first()
        assertEquals(listOf("charge-1", "charge-2", "charge-old"), year.charges.map { it.id })
        assertEquals(1, year.undated)
        assertEquals(Money(6_413), year.total)
        assertEquals(Money(1_200), year.parking)
        assertEquals(Money(5_213), year.energy)
        assertEquals(0, year.kwh.compareTo(BigDecimal("90.125")))
        assertEquals(0, year.freeKwh.compareTo(BigDecimal("30")))
        assertEquals(BigDecimal("0.71"), year.perKwh)
        assertEquals(Money(2_138), year.average)
    }

    @Test
    fun months_countOnlyDatedCharges() {
        val year = chargeYears(charges).first()
        assertEquals(12, year.months.size)
        assertEquals(ChargeMonth(YearMonth.of(2026, 10), Money(5_413), 1), year.months[9])
        assertEquals(ChargeMonth(YearMonth.of(2026, 9), Money.ZERO, 1), year.months[8])
        assertEquals(Money(5_413), year.months.fold(Money.ZERO) { sum, month -> sum + month.total })
        assertTrue(chargeYears(listOf(charges[3])).single().months.isEmpty())
    }

    @Test
    fun sameDay_keepsTheOrderOfEntry() {
        val first = charges[0].copy(id = "a", order = 1)
        val second = charges[0].copy(id = "b", order = 2)
        assertEquals(listOf("b", "a"), chargeYears(listOf(first, second)).single().charges.map { it.id })
    }

    @Test
    fun nothingCharged_hasNoAverages() {
        assertTrue(chargeYears(emptyList()).isEmpty())
        val parkingOnly = charges[0].copy(kwh = BigDecimal.ZERO)
        assertNull(chargeYears(listOf(parkingOnly)).single().perKwh)
        assertNull(ChargeYear(2026, emptyList(), Money.ZERO, Money.ZERO, Money.ZERO, BigDecimal.ZERO, emptyList(), 0).average)
    }

    @Test
    fun badCharges_areRefused() {
        assertThrows(IllegalArgumentException::class.java) { charges[0].copy(date = LocalDate.of(2025, 1, 1)) }
        assertThrows(IllegalArgumentException::class.java) { charges[0].copy(kwh = BigDecimal("-1")) }
        assertThrows(IllegalArgumentException::class.java) { charges[0].copy(pricePerKwh = BigDecimal("-1")) }
        assertThrows(IllegalArgumentException::class.java) { charges[0].copy(parking = Money(-1)) }
    }
}
