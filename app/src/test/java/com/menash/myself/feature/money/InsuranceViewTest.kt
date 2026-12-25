package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsuranceViewTest {
    private val today = LocalDate.of(2026, 12, 25)
    private fun policy(id: String, kind: InsuranceKind, insurer: String) =
        InsurancePolicy(id, kind, insurer, "", listOf("א"), Money(10_000), emptySet(), null, today)

    @Test fun emptyHasNoSnapshot() {
        val view = insuranceView(emptyList(), today)
        assertTrue(view.policies.isEmpty())
        assertNull(view.snapshot)
    }

    @Test fun policiesSortByKindThenInsurer() {
        val view = insuranceView(
            listOf(policy("c", InsuranceKind.CAR_MANDATORY, "א"), policy("b", InsuranceKind.HEALTH, "ת"), policy("a", InsuranceKind.HEALTH, "ב")),
            today,
        )
        assertEquals(listOf("a", "b", "c"), view.policies.map { it.id })
        assertEquals(Money(30_000), view.snapshot?.monthly)
    }

    @Test fun insuredNamesSplitsTrimsAndDropsRepeats() {
        assertEquals(listOf("דנה", "יואב"), insuredNames(" דנה, יואב ,, דנה"))
        assertEquals(listOf("א", "ב"), insuredNames("א،ב"))
    }

    @Test fun datesAcceptDotsSlashesAndDashes() {
        assertEquals(LocalDate.of(2027, 3, 1), parseInsuranceDate("1.3.2027").getOrNull())
        assertEquals(LocalDate.of(2027, 3, 1), parseInsuranceDate("01/03/2027").getOrNull())
        assertEquals(LocalDate.of(2027, 3, 1), parseInsuranceDate("1-3-2027").getOrNull())
        assertNull(parseInsuranceDate("  ").getOrThrow())
        assertTrue(parseInsuranceDate("31.2.2027").isFailure)
    }

    @Test fun yearlyPremiumIsDividedBy12HalfUp() {
        val draft = InsuranceDraft(insurer = " הראל ", insured = "דנה", premium = "1000", yearly = true, coverages = setOf(Coverage.SURGERY_ISRAEL))
        val result = buildPolicy(draft, today) { "new" } as InsuranceResult.Ok
        assertEquals(Money(8_333), result.policy.monthlyPremium)
        assertEquals("הראל", result.policy.insurer)
        assertEquals("new", result.policy.id)
        assertEquals(today, result.policy.lastUpdated)
    }

    @Test fun invalidFieldsAreNamed() {
        val ok = InsuranceDraft(insurer = "הראל", insured = "דנה", premium = "100")
        assertEquals(InsuranceResult.Invalid(InsuranceField.INSURER), buildPolicy(ok.copy(insurer = " "), today) { "x" })
        assertEquals(InsuranceResult.Invalid(InsuranceField.INSURED), buildPolicy(ok.copy(insured = ", "), today) { "x" })
        assertEquals(InsuranceResult.Invalid(InsuranceField.PREMIUM), buildPolicy(ok.copy(premium = "abc"), today) { "x" })
        assertEquals(InsuranceResult.Invalid(InsuranceField.RENEWS_ON), buildPolicy(ok.copy(renewsOn = "מחר"), today) { "x" })
    }

    @Test fun draftRoundTripsThroughEditing() {
        val policy = InsurancePolicy("p", InsuranceKind.LIFE, "מגדל", "ריסק", listOf("דנה", "יואב"), Money(12_345), setOf(Coverage.DEATH), LocalDate.of(2027, 1, 5), today, "הערה")
        val draft = insuranceDraftOf(policy)
        assertEquals("דנה, יואב", draft.insured)
        assertEquals("5.1.2027", draft.renewsOn)
        val rebuilt = buildPolicy(draft, today) { "x" } as InsuranceResult.Ok
        assertEquals(policy, rebuilt.policy)
    }
}
