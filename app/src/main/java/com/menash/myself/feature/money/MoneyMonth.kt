package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.domain.Asset
import com.menash.myself.feature.money.domain.CardCharge
import com.menash.myself.feature.money.domain.Currency
import com.menash.myself.feature.money.domain.ExpenseClass
import com.menash.myself.feature.money.domain.MoneyItems
import com.menash.myself.feature.money.domain.MonthPlan
import com.menash.myself.feature.money.domain.cushionMonths
import com.menash.myself.feature.money.domain.forMonth
import com.menash.myself.feature.money.domain.isStale
import com.menash.myself.feature.money.domain.monthPlan
import com.menash.myself.feature.money.domain.PensionSnapshot
import com.menash.myself.feature.money.domain.netWorth
import com.menash.myself.feature.money.domain.pensionSnapshot
import com.menash.myself.feature.money.domain.totalWorth
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.StoredTransaction
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/**
 * Screen-ready view of one month. Every amount here comes from an engine call
 * (monthPlan, netWorth, cushionMonths, isStale, pensionSnapshot, totalWorth); nothing is added or divided in this file.
 * A single item's monthly amount is monthPlan of a [MoneyItems] that holds only that item.
 */
enum class MonthRowKind { INCOME, FIXED, CURRENT, PERIODIC, INSTALLMENTS, DEBTS, SAVINGS }

/**
 * [monthly] is null for a USD subscription left out because no rate is stored.
 * [actual] stays null until imported transactions exist (planVsActual); the screen shows it only when set.
 */
data class MonthRowItem(val entry: MoneyEntry, val name: String, val monthly: Money?, val actual: Money? = null)

data class MonthRow(val kind: MonthRowKind, val total: Money, val items: List<MonthRowItem>, val actual: Money? = null, val actualKnown: Boolean = true)

private const val TOP_CATEGORIES = 8

/** One stacked-bar segment; the bar draws segments in proportion to [amount]. */
data class BarSegment(val kind: MonthRowKind?, val amount: Money)

sealed interface MonthView {
    data class ActualOnly(
        val income: Money, val spent: Money, val unassigned: Money?, val importedLines: Int,
        val top: CategoryTop, val closed: Boolean,
    ) : MonthView {
        val saving: Money get() = income - spent
    }
    data class Empty(val usdRateMissing: Boolean = false) : MonthView
    data class Planned(
        val plan: MonthPlan.Planned,
        val rows: List<MonthRow>,
        val cardCharges: List<CardCharge>,
        val bar: List<BarSegment>,
        val usdRateMissing: Boolean,
        /** Imported spending this month with no known category (uncategorised lines, cash, card bills without details). */
        val unassigned: Money? = null,
        /** Imported lines billed this month, shown or not; 0 hides the transactions entry. */
        val importedLines: Int = 0,
        /** The headline; null only before [buildMoneyMonth] fills it. */
        val status: MonthStatus? = null,
        /** Plan vs actual per category once lines are imported (planVsActual), for the month's charts. */
        val categoryActuals: List<com.menash.myself.feature.money.domain.CategoryActual> = emptyList(),
        /** The month's largest categories by actual spending, for the chart. */
        val top: CategoryTop = CategoryTop(emptyList(), 0),
    ) : MonthView
}

data class AssetRow(val asset: Asset, val stale: Boolean)

data class BigPicture(
    /** Assets minus liabilities plus bank balances (signed); null when none is stored, so no invented zero is shown. */
    val netWorth: Money?,
    val assets: List<AssetRow>,
    /** Null while the month has no plan or no planned expenses. */
    val cushionMonths: Double?,
    val debts: List<MoneyEntry.DebtEntry>,
    val savings: List<MoneyEntry.SavingEntry>,
    /** Stored "האם אפשר?" goals; the entry row says how many. */
    val goalCount: Int = 0,
    /** The first goal, for its tile. */
    val goal: com.menash.myself.feature.money.domain.Goal? = null,
    val subscriptions: SubscriptionsSummary = SubscriptionsSummary(0, null, 0),
    /** The newest year of car charging; null while none is stored. */
    val charging: com.menash.myself.feature.money.domain.ChargeYear? = null,
    /** Signed maaser balance (positive is still owed); null until the count has a start month. */
    val titheBalance: Money? = null,
    /** The closed-months average saving; null until a month is closed. */
    val monthlySaving: Money? = null,
    /** True when [cushionMonths] divides by the closed months' average spending rather than the plan. */
    val cushionFromClosed: Boolean = false,
    /** Today's pension, hishtalmut and gemel picture; null while no fund is stored. Not liquid, so not in the cushion. */
    val pension: PensionSnapshot? = null,
    /** [netWorth] plus the funds' value; null while neither exists. */
    val totalWorth: Money? = netWorth,
    /** Income and spending of the last 6 months, for the chart; closed, so far, or missing. */
    val flows: List<MonthFlowPoint> = emptyList(),
    /** Net worth after each closed month with balances, then today. */
    val worth: List<WorthPoint> = emptyList(),
    val averagesFrom: YearMonth? = null,
    val averagesCurrentMonth: YearMonth? = null,
    /** Today's accounts, overdraft and interest ("עכשיו"). Built against today's month; the view model keeps the current month's. */
    /** The insurance policies' cost and overlaps; null while none is stored. */
    val insurance: com.menash.myself.feature.money.domain.InsuranceSnapshot? = null,
    /** The investment portfolio, from the update file; null while none is stored. */
    val investments: InvestmentsView? = null,
    val now: NowView = NowView(emptyList(), null, null, null),
)

/** [month] is the month shown; [current] is today's month. The big picture is always today's. */
data class MoneyMonth(val month: YearMonth, val view: MonthView, val bigPicture: BigPicture, val current: YearMonth = month, val earliest: YearMonth = current.minusMonths(12), val pendingClose: List<YearMonth> = emptyList()) {
    val canGoNext: Boolean get() = month < current
    val canGoBack: Boolean get() = month > earliest
}

/**
 * [usdToIls] is the stored Bank of Israel rate, or null when none is stored. [transactions] are the imported
 * lines; with none the month shows the plan only.
 */
fun buildMoneyMonth(
    data: MoneyData,
    month: YearMonth,
    today: LocalDate,
    usdToIls: BigDecimal?,
    transactions: List<StoredTransaction> = emptyList(),
    memory: ImportMemory = ImportMemory(),
): MoneyMonth {
    val rate = usdToIls?.takeIf { it > BigDecimal.ZERO }
    val active = data.items.forMonth(month, today)
    val missingUsd = if (rate == null) active.subscriptions.filter { it.currency == Currency.USD } else emptyList()
    val missingIds = missingUsd.map { it.id }.toSet()
    // Only items with a known plan for this month belong in the month screen. In particular,
    // a recurring amount created later must not turn an older imported month into a zero plan.
    val items = active.copy(subscriptions = active.subscriptions.filter { it.id !in missingIds })
    val plan = monthPlan(month, items, rate)
    val usual = usualSpending(transactions, month, memory, data.categories)
    val view = when (plan) {
        // A month whose only items are USD subscriptions without a rate stays a set-up month, with the chip.
        MonthPlan.Empty -> {
            val lines = com.menash.myself.feature.money.importer.monthLines(transactions, month, memory, data.categories)
            if (lines.lines.isEmpty()) MonthView.Empty(usdRateMissing = missingUsd.isNotEmpty())
            else {
                val actuals = com.menash.myself.feature.money.domain.planVsActual(month,
                    com.menash.myself.feature.money.domain.MoneyItems(),
                    com.menash.myself.feature.money.importer.toTransactions(transactions, memory), rate).categories
                val unassigned = com.menash.myself.feature.money.domain.sumMoney(lines.lines.filter { it.unassigned }.mapNotNull { it.row.charge })
                MonthView.ActualOnly(lines.income, lines.spent, unassigned.takeUnless { it.isZero() }, lines.lines.size,
                    topCategories(actuals, data.categories, TOP_CATEGORIES, usual), data.closedMonths.any { it.month == month })
            }
        }
        is MonthPlan.Planned -> MonthView.Planned(
            plan = plan,
            rows = rows(active, plan, month, rate, missingIds),
            cardCharges = plan.cardCharges,
            bar = bar(plan),
            usdRateMissing = missingUsd.isNotEmpty(),
        ).let { withActuals(it, data.copy(items = items), month, rate, transactions, memory) }
            .let { it.copy(top = topCategories(it.categoryActuals, data.categories, TOP_CATEGORIES, usual)) }
            .let { it.copy(status = monthStatus(it, data.closedMonths.lastOrNull { c -> c.month == month }, transactions, month)) }
    }
    val planned = (view as? MonthView.Planned)?.plan
    val closed = closedFigures(data.closedMonths, data.averagesFrom)
    val closedCushion = closed.averageExpenses?.let { cushionMonths(data.assets, it) }
    // Bank accounts count with their sign: an overdraft lowers the net worth like a liability.
    val investments = buildInvestmentsView(data.investments)
    // The portfolio counts once: from its own rows when they have a quote, else from the asset the maaser screen names.
    val investWorth = investments?.returns?.valueIls
    val assetsForWorth = if (investWorth != null) data.assets.filter { it.id != data.tithe?.portfolioAssetId } else data.assets
    val liquidWorth = listOfNotNull(
        assetsForWorth.takeIf { it.isNotEmpty() }?.let { netWorth(it) },
        investWorth,
        data.bankAccounts.takeIf { it.isNotEmpty() }?.let { accounts -> com.menash.myself.feature.money.domain.sumMoney(accounts.map { it.balance }) },
    ).takeIf { it.isNotEmpty() }?.let { com.menash.myself.feature.money.domain.sumMoney(it) }
    val pension = data.pensionFunds.takeIf { it.isNotEmpty() }?.let { pensionSnapshot(it, today) }
    return MoneyMonth(
        month = month,
        current = YearMonth.from(today),
        view = view,
        pendingClose = monthsAwaitingClose(today, transactions, data.closedMonths),
        bigPicture = BigPicture(
            netWorth = liquidWorth,
            assets = data.assets.map { AssetRow(it, isStale(it, today)) },
            cushionMonths = closedCushion ?: planned?.let { cushionMonths(data.assets, it) },
            debts = data.items.debts.map { MoneyEntry.DebtEntry(it) },
            savings = data.items.savings.map { MoneyEntry.SavingEntry(it) },
            goalCount = data.goals.size,
            goal = data.goals.firstOrNull(),
            subscriptions = subscriptionsView(data, today, rate, transactions, memory).let { SubscriptionsSummary(it.rows.size, it.monthlyTotal, it.unlisted.size) },
            charging = com.menash.myself.feature.money.domain.chargeYears(data.charges).firstOrNull(),
            titheBalance = titheFromImports(data, month, transactions, memory)?.balance,
            monthlySaving = closed.monthlySaving,
            cushionFromClosed = closedCushion != null,
            averagesFrom = data.averagesFrom,
            averagesCurrentMonth = YearMonth.from(today),
            pension = pension,
            totalWorth = totalWorth(liquidWorth, pension),
            flows = monthFlows(data.closedMonths, transactions, memory, data.categories, YearMonth.from(today)),
            worth = worthHistory(data.closedMonths, liquidWorth, YearMonth.from(today)),
            investments = investments,
            insurance = data.insurancePolicies.takeIf { it.isNotEmpty() }?.let { com.menash.myself.feature.money.domain.insuranceSnapshot(it, today) },
            now = buildNowView(data.bankAccounts, data.items.debts, view.takeIf { month == YearMonth.from(today) }, today),
        ),
    )
}

private fun rows(
    all: MoneyItems,
    plan: MonthPlan.Planned,
    month: YearMonth,
    rate: BigDecimal?,
    missingIds: Set<String>,
): List<MonthRow> {
    fun single(items: MoneyItems): MonthPlan.Planned = monthPlan(month, items, rate) as MonthPlan.Planned

    fun classItems(klass: ExpenseClass): List<MonthRowItem> =
        all.fixedExpenses.filter { it.klass == klass }.map {
            MonthRowItem(MoneyEntry.FixedExpenseEntry(it), it.name, single(MoneyItems(fixedExpenses = listOf(it))).fixed)
        } + all.subscriptions.filter { it.klass == klass }.map {
            val monthly = if (it.id in missingIds) null else single(MoneyItems(subscriptions = listOf(it))).subscriptions
            MonthRowItem(MoneyEntry.SubscriptionEntry(it), it.name, monthly)
        } + all.variableBudgets.filter { it.klass == klass }.map {
            MonthRowItem(MoneyEntry.VariableBudgetEntry(it), it.name, single(MoneyItems(variableBudgets = listOf(it))).variable)
        } + if (klass == ExpenseClass.PERIODIC) {
            all.periodicBudgets.map {
                MonthRowItem(MoneyEntry.PeriodicBudgetEntry(it), it.name, single(MoneyItems(periodicBudgets = listOf(it))).periodic)
            }
        } else {
            emptyList()
        }

    val rows = listOf(
        MonthRow(MonthRowKind.INCOME, plan.income, all.incomes.map {
            MonthRowItem(MoneyEntry.IncomeEntry(it), it.name, single(MoneyItems(incomes = listOf(it))).income)
        }),
        MonthRow(MonthRowKind.FIXED, plan.byClass[ExpenseClass.FIXED] ?: Money.ZERO, classItems(ExpenseClass.FIXED)),
        MonthRow(MonthRowKind.CURRENT, plan.byClass[ExpenseClass.CURRENT] ?: Money.ZERO, classItems(ExpenseClass.CURRENT)),
        MonthRow(MonthRowKind.PERIODIC, plan.byClass[ExpenseClass.PERIODIC] ?: Money.ZERO, classItems(ExpenseClass.PERIODIC)),
        MonthRow(MonthRowKind.INSTALLMENTS, plan.installments, all.installments.map {
            MonthRowItem(MoneyEntry.InstallmentEntry(it), it.name, single(MoneyItems(installments = listOf(it))).installments)
        }),
        MonthRow(MonthRowKind.DEBTS, plan.debtPayments, all.debts.map {
            MonthRowItem(MoneyEntry.DebtEntry(it), it.creditor, single(MoneyItems(debts = listOf(it))).debtPayments)
        }),
        MonthRow(MonthRowKind.SAVINGS, plan.savingDeposits, all.savings.map {
            MonthRowItem(MoneyEntry.SavingEntry(it), it.name, single(MoneyItems(savings = listOf(it))).savingDeposits)
        }),
    )
    return rows.filterNot { it.total.isZero() && it.items.isEmpty() }
}

private fun bar(plan: MonthPlan.Planned): List<BarSegment> = listOf(
    BarSegment(MonthRowKind.FIXED, plan.byClass[ExpenseClass.FIXED] ?: Money.ZERO),
    BarSegment(MonthRowKind.CURRENT, plan.byClass[ExpenseClass.CURRENT] ?: Money.ZERO),
    BarSegment(MonthRowKind.PERIODIC, plan.byClass[ExpenseClass.PERIODIC] ?: Money.ZERO),
    BarSegment(MonthRowKind.INSTALLMENTS, plan.installments),
    BarSegment(MonthRowKind.DEBTS, plan.debtPayments),
    BarSegment(MonthRowKind.SAVINGS, plan.savingDeposits),
    BarSegment(null, plan.expectedSurplus),
).filter { it.amount.isPositive() }
