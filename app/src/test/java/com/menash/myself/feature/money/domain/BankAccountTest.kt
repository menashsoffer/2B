package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class BankAccountTest {
    private val day = LocalDate.of(2026, 12, 25)

    @Test
    fun aNegativeBalance_isAllowed_andDefaultsAreZero() {
        val account = BankAccount("a", "עו״ש", Money(-1), day)
        assertEquals(Money(-1), account.balance)
        assertEquals(Money.ZERO, account.creditLine)
        assertEquals(BigDecimal.ZERO, account.overdraftRatePercent)
        assertEquals(BigDecimal.ZERO, account.creditRatePercent)
    }

    @Test
    fun badValues_areRejected() {
        assertThrows(IllegalArgumentException::class.java) { BankAccount(" ", "x", Money.ZERO, day) }
        assertThrows(IllegalArgumentException::class.java) { BankAccount("a", " ", Money.ZERO, day) }
        assertThrows(IllegalArgumentException::class.java) { BankAccount("a", "x", Money.ZERO, day, creditLine = Money(-1)) }
        assertThrows(IllegalArgumentException::class.java) { BankAccount("a", "x", Money.ZERO, day, overdraftRatePercent = BigDecimal("-0.01")) }
        assertThrows(IllegalArgumentException::class.java) { BankAccount("a", "x", Money.ZERO, day, creditRatePercent = BigDecimal("100.01")) }
        assertEquals(BigDecimal(100), BankAccount("a", "x", Money.ZERO, day, overdraftRatePercent = BigDecimal(100)).overdraftRatePercent)
    }
}
