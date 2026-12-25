package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.Category
import com.menash.myself.feature.money.domain.Goal
import com.menash.myself.feature.money.domain.sumMoney
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.StoredTransaction
import com.menash.myself.feature.money.importer.monthLines
import java.time.YearMonth

/*
 * What the data screens say about a number: the newest month that has data, what the net worth is made of, and
 * whether a category is as usual (docs/design/PRESENTATION.md). Pure functions, so no screen does arithmetic.
 */

/** The newest month with numbers. A new month starts empty, so it is often not today's month. */
fun newestMonth(flows: List<MonthFlowPoint>): MonthFlowPoint? = flows.lastOrNull { it.state != FlowState.MISSING }

val MonthFlowPoint.left: Money get() = income - expenses

enum class WorthKind { PORTFOLIO, PENSION, ACCOUNTS }

data class WorthPart(val kind: WorthKind, val amount: Money)

/** The net worth split by where it sits; accounts, other assets and debts are one signed part. Zero parts are left out. */
fun worthParts(picture: BigPicture): List<WorthPart> {
    val portfolio = picture.investments?.returns?.valueIls ?: Money.ZERO
    val liquid = picture.netWorth ?: Money.ZERO
    return listOf(
        WorthPart(WorthKind.PORTFOLIO, portfolio),
        WorthPart(WorthKind.PENSION, picture.pension?.value ?: Money.ZERO),
        WorthPart(WorthKind.ACCOUNTS, liquid - portfolio),
    ).filterNot { it.amount.isZero() }
}

/** The stored subscriptions' cost, and charges that look like one and are not listed yet. */
data class SubscriptionsSummary(val count: Int, val monthly: Money?, val unlisted: Int)

/** How much of a goal is already set aside, 0 to 1. */
val Goal.progress: Float get() = if (amount.isPositive()) (allocated.agorot.toDouble() / amount.agorot).toFloat().coerceIn(0f, 1f) else 0f

private const val USUAL_MONTHS = 6
private const val USUAL_MIN_MONTHS = 3

/**
 * The average spending per category in the months before [month], from imported lines. A month where more than a
 * quarter of the spending has no category would make "usual" too low, so it does not count; with fewer than
 * [USUAL_MIN_MONTHS] good months there is no usual at all and the result is empty.
 */
fun usualSpending(stored: List<StoredTransaction>, month: YearMonth, memory: ImportMemory, categories: List<Category>): Map<String, Money> {
    val good = (1L..USUAL_MONTHS).map { monthLines(stored, month.minusMonths(it), memory, categories) }.filter { lines ->
        val unassigned = sumMoney(lines.lines.filter { it.unassigned }.mapNotNull { it.row.charge })
        lines.spent.isPositive() && unassigned.agorot * 4 <= lines.spent.agorot
    }
    if (good.size < USUAL_MIN_MONTHS) return emptyMap()
    return good.flatMap { it.lines }
        .filter { it.counted && !it.unassigned && it.categoryId != null }
        .groupBy { it.categoryId!! }
        .mapValues { (_, lines) -> sumMoney(lines.mapNotNull { it.row.charge }) / good.size }
}

/** A category against its usual month. Within a tenth of it, or ₪100, it is as usual. */
sealed interface UsualGap {
    data object Same : UsualGap
    data class More(val by: Money) : UsualGap
    data class Less(val by: Money) : UsualGap
}

fun usualGap(actual: Money, usual: Money): UsualGap {
    val gap = actual - usual
    val size = kotlin.math.abs(gap.agorot)
    return when {
        size <= maxOf(10_000L, usual.agorot / 10) -> UsualGap.Same
        gap.isPositive() -> UsualGap.More(gap)
        else -> UsualGap.Less(Money(size))
    }
}
