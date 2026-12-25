package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InsuranceSnapshotTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val dana = "דנה"

    private fun policy(
        id: String,
        kind: InsuranceKind = InsuranceKind.HEALTH,
        insured: List<String> = listOf(dana),
        premium: Long = 1000,
        coverages: Set<Coverage> = setOf(Coverage.SURGERY_ABROAD),
        renewsOn: LocalDate? = null,
        lastUpdated: LocalDate = today,
    ) = InsurancePolicy(id, kind, "מבטח דמה", "תוכנית דמה", insured, Money(premium), coverages, renewsOn, lastUpdated)

    @Test
    fun emptyInput_returnsZerosAndEmptyLists() {
        val snapshot = insuranceSnapshot(emptyList(), today)
        assertEquals(Money.ZERO, snapshot.monthly)
        assertEquals(Money.ZERO, snapshot.yearly)
        assertTrue(snapshot.byPerson.isEmpty())
        assertTrue(snapshot.byKind.isEmpty())
        assertTrue(snapshot.overlaps.isEmpty())
        assertTrue(snapshot.renewingSoon.isEmpty())
        assertTrue(snapshot.pastRenewal.isEmpty())
        assertTrue(snapshot.stale.isEmpty())
    }

    @Test
    fun duplicateIds_areRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            insuranceSnapshot(listOf(policy("same"), policy("same", premium = 2000)), today)
        }
    }

    @Test
    fun monthly_sumsPremiums_andOverflowFails() {
        val snapshot = insuranceSnapshot(listOf(policy("a", premium = 1500), policy("b", premium = 2500)), today)
        assertEquals(Money(4000), snapshot.monthly)
        assertThrows(ArithmeticException::class.java) {
            insuranceSnapshot(listOf(policy("max", premium = Long.MAX_VALUE), policy("one", premium = 1)), today)
        }
    }

    @Test
    fun yearly_isMonthlyTimesTwelve_andOverflowFails() {
        assertEquals(Money(18000), insuranceSnapshot(listOf(policy("a", premium = 1500)), today).yearly)
        assertThrows(ArithmeticException::class.java) {
            insuranceSnapshot(listOf(policy("max", premium = Long.MAX_VALUE / 12 + 1)), today)
        }
    }

    @Test
    fun byPerson_countsAPolicyOnTwoPeopleInFullForEach_inFirstAppearanceOrder() {
        val shared = policy("shared", insured = listOf("יואב", dana), premium = 3000)
        val danaOnly = policy("dana-only", insured = listOf(dana), premium = 1000)
        val snapshot = insuranceSnapshot(listOf(shared, danaOnly), today)
        assertEquals(listOf("יואב", dana), snapshot.byPerson.map { it.person })
        assertEquals(PersonCost("יואב", Money(3000), listOf("shared")), snapshot.byPerson[0])
        assertEquals(PersonCost(dana, Money(4000), listOf("shared", "dana-only")), snapshot.byPerson[1])
        assertEquals(Money(4000), snapshot.monthly)
    }

    @Test
    fun byKind_sumsAndCounts_mostExpensiveFirst_tiesByEnumOrder() {
        val snapshot = insuranceSnapshot(
            listOf(
                policy("life", kind = InsuranceKind.LIFE, premium = 2000),
                policy("health-a", kind = InsuranceKind.HEALTH, premium = 1000),
                policy("dental", kind = InsuranceKind.DENTAL, premium = 500),
                policy("health-b", kind = InsuranceKind.HEALTH, premium = 1000),
            ),
            today,
        )
        assertEquals(
            listOf(
                KindCost(InsuranceKind.HEALTH, Money(2000), 2),
                KindCost(InsuranceKind.LIFE, Money(2000), 1),
                KindCost(InsuranceKind.DENTAL, Money(500), 1),
            ),
            snapshot.byKind,
        )
    }

    @Test
    fun overlaps_samePersonAndCoverageInTwoPolicies() {
        val first = policy("a", coverages = setOf(Coverage.SURGERY_ABROAD, Coverage.DRUGS_OUTSIDE_BASKET))
        val second = policy("b", coverages = setOf(Coverage.SURGERY_ABROAD))
        assertEquals(
            listOf(Overlap(dana, Coverage.SURGERY_ABROAD, listOf("a", "b"))),
            insuranceSnapshot(listOf(first, second), today).overlaps,
        )
    }

    @Test
    fun threePolicies_sameCoverageForOnePerson_areOneOverlapInInputOrder() {
        val snapshot = insuranceSnapshot(listOf(policy("c"), policy("a"), policy("b")), today)
        assertEquals(listOf(Overlap(dana, Coverage.SURGERY_ABROAD, listOf("c", "a", "b"))), snapshot.overlaps)
    }

    @Test
    fun sameCoverageOnDifferentPeople_isNotAnOverlap() {
        val snapshot = insuranceSnapshot(
            listOf(policy("dana", insured = listOf(dana)), policy("yoav", insured = listOf("יואב"))),
            today,
        )
        assertTrue(snapshot.overlaps.isEmpty())
    }

    @Test
    fun overlaps_sortByPersonFirstAppearance_thenCoverageEnumOrder() {
        val yoavLate = policy("y2", insured = listOf("יואב"), coverages = setOf(Coverage.DEATH, Coverage.SURGERY_ISRAEL))
        val danaFirst = policy("d1", insured = listOf(dana), coverages = setOf(Coverage.DEATH, Coverage.SURGERY_ISRAEL))
        val yoavFirst = policy("y1", insured = listOf("יואב"), coverages = setOf(Coverage.DEATH, Coverage.SURGERY_ISRAEL))
        val danaSecond = policy("d2", insured = listOf(dana), coverages = setOf(Coverage.DEATH, Coverage.SURGERY_ISRAEL))
        assertEquals(
            listOf(
                Overlap("יואב", Coverage.SURGERY_ISRAEL, listOf("y2", "y1")),
                Overlap("יואב", Coverage.DEATH, listOf("y2", "y1")),
                Overlap(dana, Coverage.SURGERY_ISRAEL, listOf("d1", "d2")),
                Overlap(dana, Coverage.DEATH, listOf("d1", "d2")),
            ),
            insuranceSnapshot(listOf(yoavLate, danaFirst, yoavFirst, danaSecond), today).overlaps,
        )
    }

    @Test
    fun renewingSoon_includesTodayAndPlus60_excludesPlus61AndMissingDate() {
        val onToday = policy("on-today", renewsOn = today)
        val plus60 = policy("plus-60", renewsOn = today.plusDays(60))
        val plus61 = policy("plus-61", renewsOn = today.plusDays(61))
        val missing = policy("missing", renewsOn = null)
        val snapshot = insuranceSnapshot(listOf(plus61, plus60, missing, onToday), today)
        assertEquals(listOf(onToday, plus60), snapshot.renewingSoon)
    }

    @Test
    fun renewingSoon_nearestFirst_tiesById() {
        val laterB = policy("b", renewsOn = today.plusDays(10))
        val laterA = policy("a", renewsOn = today.plusDays(10))
        val sooner = policy("z", renewsOn = today.plusDays(2))
        assertEquals(listOf("z", "a", "b"), insuranceSnapshot(listOf(laterB, laterA, sooner), today).renewingSoon.map { it.id })
    }

    @Test
    fun pastRenewal_beforeToday_oldestFirst_tiesById() {
        val olderB = policy("b", renewsOn = today.minusDays(10))
        val olderA = policy("a", renewsOn = today.minusDays(10))
        val recent = policy("z", renewsOn = today.minusDays(1))
        val onToday = policy("on-today", renewsOn = today)
        val missing = policy("missing")
        val snapshot = insuranceSnapshot(listOf(recent, olderB, onToday, missing, olderA), today)
        assertEquals(listOf("a", "b", "z"), snapshot.pastRenewal.map { it.id })
    }

    @Test
    fun stale_exactlyTwelveMonthsIsFresh_oneDayMoreIsStale_keepsInputOrder() {
        val exact = policy("exact", lastUpdated = today.minusMonths(12))
        val laterInList = policy("later", lastUpdated = today.minusMonths(12).minusDays(1))
        val earlierInList = policy("earlier", lastUpdated = today.minusMonths(13))
        val fresh = policy("fresh", lastUpdated = today)
        val snapshot = insuranceSnapshot(listOf(laterInList, exact, fresh, earlierInList), today)
        assertEquals(listOf("later", "earlier"), snapshot.stale.map { it.id })
    }
}
