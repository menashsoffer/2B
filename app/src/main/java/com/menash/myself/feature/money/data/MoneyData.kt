package com.menash.myself.feature.money.data

import com.menash.myself.feature.money.CarPlan
import java.time.YearMonth
import com.menash.myself.feature.money.domain.Asset
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.Card
import com.menash.myself.feature.money.domain.Category
import com.menash.myself.feature.money.domain.ClosedMonth
import com.menash.myself.feature.money.domain.Debt
import com.menash.myself.feature.money.domain.Donation
import com.menash.myself.feature.money.domain.FixedExpense
import com.menash.myself.feature.money.domain.Goal
import com.menash.myself.feature.money.domain.Income
import com.menash.myself.feature.money.domain.InstallmentPurchase
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.MoneyItems
import com.menash.myself.feature.money.domain.PensionFund
import com.menash.myself.feature.money.domain.PeriodicBudget
import com.menash.myself.feature.money.domain.Saving
import com.menash.myself.feature.money.domain.Subscription
import com.menash.myself.feature.money.domain.TitheSettings
import com.menash.myself.feature.money.domain.VariableBudget
import com.menash.myself.feature.money.domain.AccountEvent
import com.menash.myself.feature.money.domain.CashFlow
import com.menash.myself.feature.money.domain.ChomeshPayment
import com.menash.myself.feature.money.domain.InvestmentData
import com.menash.myself.feature.money.domain.InvestmentQuote
import com.menash.myself.feature.money.domain.Trade

/** Firestore subcollections under households/{hid}. The document id is the engine id. */
enum class MoneyCollection(val path: String) {
    CARDS("cards"),
    INCOMES("incomes"),
    FIXED_EXPENSES("fixedExpenses"),
    SUBSCRIPTIONS("subscriptions"),
    VARIABLE_BUDGETS("variableBudgets"),
    INSTALLMENTS("installments"),
    PERIODIC_BUDGETS("periodicBudgets"),
    DEBTS("debts"),
    SAVINGS("savings"),
    ASSETS("assets"),
    CATEGORIES("categories"),
    GOALS("goals"),
    DONATIONS("donations"),
    TITHE("tithe"),
    AVERAGES_SETTINGS("averagesSettings"),
    /** One document per closed month, id "yyyy-MM". */
    CLOSED_MONTHS("closedMonths"),
    /** One document, "settings": the car categories and the new-car comparison. */
    CAR("car"),
    PENSION_FUNDS("pensionFunds"),
    /** One document per charge of the electric car. */
    CHARGES("charges"),
    /** One document per current account (עו"ש). */
    BANK_ACCOUNTS("bankAccounts"),
    /** One document per insurance policy. */
    INSURANCE_POLICIES("insurancePolicies"),
    /** The investment portfolio (docs/money/INVESTMENTS.md): one document per trade, flow, ledger line, chomesh payment. */
    INVEST_TRADES("investTrades"),
    INVEST_FLOWS("investFlows"),
    INVEST_EVENTS("investEvents"),
    CHOMESH_PAYMENTS("chomeshPayments"),
    /** One document, "quote": prices, cash and the dollar rate the portfolio is valued at. */
    INVEST_QUOTE("investQuote"),
}

/** Everything the money pillar stores for one household. [householdReady] is false while no household is active. */
data class MoneyData(
    val householdReady: Boolean = false,
    val cards: List<Card> = emptyList(),
    val items: MoneyItems = MoneyItems(),
    val assets: List<Asset> = emptyList(),
    val categories: List<Category> = emptyList(),
    /** "האם אפשר?" goals: a trip, a car, a flat. */
    val goals: List<Goal> = emptyList(),
    val donations: List<Donation> = emptyList(),
    /** Null until the household sets where its maaser count starts. */
    val tithe: TitheSettings? = null,
    val averagesFrom: YearMonth? = null,
    /** Frozen months, oldest first. */
    val closedMonths: List<ClosedMonth> = emptyList(),
    /** Null until the car screen saves its settings; the defaults apply until then. */
    val car: CarPlan? = null,
    /** Pension, hishtalmut and gemel funds: a current snapshot, updated by hand from the quarterly report. */
    val pensionFunds: List<PensionFund> = emptyList(),
    /** The charging log. It explains the car's cost and is not added to expenses: the card lines already are. */
    val charges: List<CarCharge> = emptyList(),
    /** Current accounts. [BankAccount.balance] may be negative: below zero is an overdraft. */
    val bankAccounts: List<BankAccount> = emptyList(),
    /** Insurance policies of the household. */
    val insurancePolicies: List<InsurancePolicy> = emptyList(),
    /** The investment portfolio, from the update file. */
    val investments: InvestmentData = InvestmentData(),
)

/** One stored document: an engine value and the collection it lives in. */
sealed interface MoneyEntry {
    val id: String
    val collection: MoneyCollection

    data class CardEntry(val value: Card) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.CARDS
    }
    data class IncomeEntry(val value: Income) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.INCOMES
    }
    data class FixedExpenseEntry(val value: FixedExpense) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.FIXED_EXPENSES
    }
    data class SubscriptionEntry(val value: Subscription) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.SUBSCRIPTIONS
    }
    data class VariableBudgetEntry(val value: VariableBudget) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.VARIABLE_BUDGETS
    }
    data class InstallmentEntry(val value: InstallmentPurchase) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.INSTALLMENTS
    }
    data class PeriodicBudgetEntry(val value: PeriodicBudget) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.PERIODIC_BUDGETS
    }
    data class DebtEntry(val value: Debt) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.DEBTS
    }
    data class SavingEntry(val value: Saving) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.SAVINGS
    }
    data class AssetEntry(val value: Asset) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.ASSETS
    }
    data class GoalEntry(val value: Goal) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.GOALS
    }
    data class DonationEntry(val value: Donation) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.DONATIONS
    }
    data class TitheEntry(val value: TitheSettings) : MoneyEntry {
        override val id get() = TitheSettings.ID
        override val collection get() = MoneyCollection.TITHE
    }
    data class AveragesSettingsEntry(val averagesFrom: YearMonth?) : MoneyEntry {
        override val id get() = "settings"
        override val collection get() = MoneyCollection.AVERAGES_SETTINGS
    }
    data class ClosedMonthEntry(val value: ClosedMonth) : MoneyEntry {
        override val id get() = value.month.toString()
        override val collection get() = MoneyCollection.CLOSED_MONTHS
    }
    data class CarEntry(val value: CarPlan) : MoneyEntry {
        override val id get() = CarPlan.ID
        override val collection get() = MoneyCollection.CAR
    }
    data class PensionFundEntry(val value: PensionFund) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.PENSION_FUNDS
    }
    data class ChargeEntry(val value: CarCharge) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.CHARGES
    }
    data class BankAccountEntry(val value: BankAccount) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.BANK_ACCOUNTS
    }
    data class InsurancePolicyEntry(val value: InsurancePolicy) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.INSURANCE_POLICIES
    }
    data class TradeEntry(val value: Trade) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.INVEST_TRADES
    }
    data class CashFlowEntry(val value: CashFlow) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.INVEST_FLOWS
    }
    data class AccountEventEntry(val value: AccountEvent) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.INVEST_EVENTS
    }
    data class ChomeshPaymentEntry(val value: ChomeshPayment) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.CHOMESH_PAYMENTS
    }
    data class InvestmentQuoteEntry(val value: InvestmentQuote) : MoneyEntry {
        override val id get() = InvestmentQuote.ID
        override val collection get() = MoneyCollection.INVEST_QUOTE
    }
    data class CategoryEntry(val value: Category) : MoneyEntry {
        override val id get() = value.id
        override val collection get() = MoneyCollection.CATEGORIES
    }
}
