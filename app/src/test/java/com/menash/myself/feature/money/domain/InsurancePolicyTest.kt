package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class InsurancePolicyTest {
    private val day = LocalDate.of(2026, 12, 25)
    private fun policy(
        id: String = "p", insurer: String = "חברה", insured: List<String> = listOf("א"), premium: Money = Money(1000),
    ) = InsurancePolicy(id, InsuranceKind.HEALTH, insurer, "", insured, premium, setOf(Coverage.SURGERY_ABROAD), null, day)

    @Test
    fun aValidPolicy_keepsItsValues_andNoteDefaultsToEmpty() {
        val p = policy(insured = listOf("א", "ב"))
        assertEquals(listOf("א", "ב"), p.insured)
        assertEquals("", p.note)
        assertEquals(Money(1000), p.monthlyPremium)
    }

    @Test
    fun badValues_areRejected() {
        assertThrows(IllegalArgumentException::class.java) { policy(id = " ") }
        assertThrows(IllegalArgumentException::class.java) { policy(insurer = " ") }
        assertThrows(IllegalArgumentException::class.java) { policy(insured = emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { policy(insured = listOf(" ")) }
        assertThrows(IllegalArgumentException::class.java) { policy(insured = listOf("א", "א")) }
        assertThrows(IllegalArgumentException::class.java) { policy(premium = Money(-1)) }
        assertEquals(Money.ZERO, policy(premium = Money.ZERO).monthlyPremium)
    }
}
