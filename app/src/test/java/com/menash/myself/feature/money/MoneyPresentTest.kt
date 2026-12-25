package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.PriceGroup
import com.menash.myself.feature.money.domain.cheapCharges
import com.menash.myself.feature.money.domain.coverageMatrix
import com.menash.myself.feature.money.domain.priceGroups
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.LineFilter
import com.menash.myself.feature.money.importer.RowStatus
import com.menash.myself.feature.money.importer.Source
import com.menash.myself.feature.money.importer.StatementRow
import com.menash.myself.feature.money.importer.StoredTransaction
import com.menash.myself.feature.money.importer.linesByDay
import com.menash.myself.feature.money.importer.monthLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/** What the data screens say about their numbers (docs/design/PRESENTATION.md). Every amount is made up. */
class MoneyPresentTest {
    private val november = YearMonth.of(2026, 11)
    private val categories = MoneySamples.empty.categories
    private val food = categories.first { it.name == "מזון" || it == categories.first() }.id

    private fun line(id: String, date: LocalDate, shekels: Long, category: String?) = StoredTransaction(
        StatementRow(id = id, source = Source.MAX, sourceId = "1234", date = date, chargeDate = date, description = "חנות $id",
            charge = Money(shekels * 100), status = RowStatus.COUNTED),
        categoryId = category,
    )

    private fun flow(month: YearMonth, state: FlowState, income: Long = 0, expenses: Long = 0) = MonthFlowPoint(month, Money(income), Money(expenses), state)

    @Test
    fun theNewestMonth_isTheLastOneWithNumbers() {
        val october = flow(november.minusMonths(1), FlowState.CLOSED, 500, 700)
        assertEquals(october, newestMonth(listOf(october, flow(november, FlowState.MISSING))))
        assertEquals(Money(-200), october.left)
        assertNull(newestMonth(listOf(flow(november, FlowState.MISSING))))
    }

    @Test
    fun usual_needsThreeMonthsThatAreMostlyAssigned() {
        fun months(count: Int) = (1L..count).map { line("m$it", november.minusMonths(it).atDay(5), 300, food) }
        assertEquals(emptyMap<String, Money>(), usualSpending(months(2), november, ImportMemory(), categories))
        assertEquals(mapOf(food to Money(30_000)), usualSpending(months(3), november, ImportMemory(), categories))
        // A month that is mostly without a category would pull the average down, so it does not count.
        val unsorted = line("x", november.minusMonths(1).atDay(6), 900, null)
        assertEquals(emptyMap<String, Money>(), usualSpending(months(3) + unsorted, november, ImportMemory(), categories))
    }

    @Test
    fun aGap_isSaidOnlyWhenItIsRealyDifferent() {
        assertEquals(UsualGap.Same, usualGap(Money(109_000), Money(100_000)))
        assertEquals(UsualGap.Same, usualGap(Money(10_000), Money(1_000)))
        assertEquals(UsualGap.More(Money(30_000)), usualGap(Money(130_000), Money(100_000)))
        assertEquals(UsualGap.Less(Money(40_000)), usualGap(Money(60_000), Money(100_000)))
    }

    @Test
    fun linesOfAMonth_areGroupedByDay_newestFirst() {
        val lines = monthLines(
            listOf(line("a", november.atDay(3), 10, food), line("b", november.atDay(7), 20, food), line("c", november.atDay(3), 5, null)),
            november, ImportMemory(), categories,
        )
        val days = linesByDay(lines.filtered(LineFilter.ALL))
        assertEquals(listOf(7, 3), days.map { it.date.dayOfMonth })
        assertEquals(Money(1_500), days.last().spent)
        assertEquals(lines.spent, days.fold(Money.ZERO) { sum, day -> sum + day.spent })
    }

    @Test
    fun charges_fallInOnePriceGroupEach() {
        val prices = listOf("0", "0.70", "0.71", "1.00", "1.01", "1.60", "2.10")
        val charges = prices.mapIndexed { i, price -> CarCharge("c$i", 2026, null, i.toLong(), BigDecimal(price), BigDecimal.TEN) }
        val groups = priceGroups(charges)
        assertEquals(listOf(2, 2, 1, 1, 1), groups.map(PriceGroup::count))
        assertNull(groups.first().from)
        assertNull(groups.last().to)
        assertEquals(4, cheapCharges(charges))
    }

    @Test
    fun theCoverageTable_putsDuplicatesFirst_andLeavesTheCarOut() {
        val day = LocalDate.of(2026, 1, 1)
        fun policy(id: String, kind: InsuranceKind, who: List<String>, vararg cover: Coverage) =
            InsurancePolicy(id, kind, "חברה", "", who, Money(1_000), cover.toSet(), null, day)
        val matrix = coverageMatrix(
            listOf(
                policy("a", InsuranceKind.HEALTH, listOf("יואב", "דנה"), Coverage.SURGERY_ISRAEL, Coverage.DRUGS_OUTSIDE_BASKET),
                policy("b", InsuranceKind.SUPPLEMENTARY, listOf("דנה"), Coverage.DRUGS_OUTSIDE_BASKET, Coverage.TESTS),
                policy("c", InsuranceKind.CAR_COMPREHENSIVE, listOf("רון"), Coverage.CAR_DAMAGE),
            ),
        )
        assertEquals(listOf("דנה", "יואב"), matrix.people)
        assertEquals(Coverage.DRUGS_OUTSIDE_BASKET, matrix.rows.first().coverage)
        assertTrue(matrix.rows.first().duplicate)
        assertEquals(listOf(2, 1), matrix.rows.first().counts)
        assertTrue(matrix.rows.none { it.coverage == Coverage.CAR_DAMAGE })
    }

    @Test
    fun aTileTappedAtHome_opensOnce() {
        val inbox = MonthTaskInbox()
        inbox.offer(MoneyArea.CHARGING)
        assertEquals(MoneyArea.CHARGING, inbox.area.value)
        assertEquals(MoneyArea.CHARGING, inbox.takeArea())
        assertNull(inbox.takeArea())
    }
}
