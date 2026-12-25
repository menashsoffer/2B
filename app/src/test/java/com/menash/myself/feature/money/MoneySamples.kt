package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.data.MoneyCollection
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.domain.AmountChange
import com.menash.myself.feature.money.domain.AmountHistory
import com.menash.myself.feature.money.domain.Asset
import com.menash.myself.feature.money.domain.AssetKind
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.feature.money.domain.AccountEvent
import com.menash.myself.feature.money.domain.AccountEventKind
import com.menash.myself.feature.money.domain.CashFlow
import com.menash.myself.feature.money.domain.ChomeshPayment
import com.menash.myself.feature.money.domain.InvestmentQuote
import com.menash.myself.feature.money.domain.Trade
import com.menash.myself.feature.money.domain.TradeKind
import com.menash.myself.feature.money.domain.Usd
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.Card
import com.menash.myself.feature.money.domain.ChargeSource
import com.menash.myself.feature.money.domain.Category
import com.menash.myself.feature.money.domain.Currency
import com.menash.myself.feature.money.domain.Debt
import com.menash.myself.feature.money.domain.Donation
import com.menash.myself.feature.money.domain.TitheSettings
import com.menash.myself.feature.money.domain.ExpenseClass
import com.menash.myself.feature.money.domain.FixedExpense
import com.menash.myself.feature.money.domain.Goal
import com.menash.myself.feature.money.domain.Frequency
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.Income
import com.menash.myself.feature.money.domain.InstallmentPurchase
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.MoneyItems
import com.menash.myself.feature.money.domain.PeriodicBudget
import com.menash.myself.feature.money.domain.Saving
import com.menash.myself.feature.money.domain.Subscription
import com.menash.myself.feature.money.domain.TitheRate
import com.menash.myself.feature.money.domain.VariableBudget
import com.menash.myself.feature.money.domain.defaultCategories
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.math.BigDecimal
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth

/** Shared money fixtures. Today is 2026-10-27, the R2 fixed clock date. */
object MoneySamples {
    val today: LocalDate = LocalDate.of(2026, 10, 27)
    val month: YearMonth = YearMonth.of(2026, 10)

    fun shekels(value: Long) = Money(value * 100)
    fun history(value: Long) = AmountHistory(listOf(AmountChange(YearMonth.of(2026, 1), shekels(value))))

    val visa = Card("card-visa", "ויזה כאל", 10)
    val max = Card("card-max", "מקס", 2)

    val salary = Income("inc-salary", "משכורת", history(18_000), TitheRate.MAASER)
    val rent = FixedExpense("fx-rent", "שכר דירה", history(5_200), categoryId = "fixed-3")
    val carInsurance = FixedExpense(
        "fx-car", "ביטוח רכב", history(3_600), Frequency.YEARLY, card = max, billingMonth = Month.MARCH,
        klass = ExpenseClass.PERIODIC, categoryId = "periodic-8",
    )
    val netflix = Subscription("sub-netflix", "נטפליקס", history(55), renewalDate = LocalDate.of(2026, 1, 5), card = visa)
    val chatGpt = Subscription(
        "sub-gpt", "ChatGPT", history(20), currency = Currency.USD, renewalDate = LocalDate.of(2026, 1, 12), card = visa,
    )
    val food = VariableBudget("var-food", "מזון", history(3_000), card = visa, categoryId = "current-1")
    val fuel = VariableBudget("var-fuel", "דלק", history(800), card = max, categoryId = "current-3")
    val fridge = InstallmentPurchase("inst-fridge", "מקרר", shekels(6_000), YearMonth.of(2026, 9), 12, YearMonth.of(2026, 10), visa)
    val holidays = PeriodicBudget("per-holidays", "periodic-16", "יהדות / חגים", shekels(4_800), YearMonth.of(2026, 1))
    val studyLoan = Debt(
        "debt-study", "קרן הלוואות", shekels(24_000), LocalDate.of(2026, 9, 30), BigDecimal.ZERO, 24, shekels(1_000),
    )
    val trip = Goal("goal-trip", "טיול משפחתי", shekels(15_000), YearMonth.of(2027, 7), allocated = shekels(2_000))
    val car = Goal("goal-car", "רכב חדש", shekels(60_000), YearMonth.of(2028, 6), newMonthlyCost = shekels(400))
    val pension = Saving("save-kids", "חיסכון לילדים", shekels(500), shekels(12_000), YearMonth.of(2030, 12))
    val checking = Asset("asset-checking", "עו\"ש", "bank", shekels(35_000), AssetKind.ASSET, true, LocalDate.of(2026, 10, 20))
    val oldFund = Asset("asset-fund", "קרן השתלמות", "fund", shekels(80_000), AssetKind.ASSET, false, LocalDate.of(2026, 5, 1))
    val overdraft = Asset("asset-od", "מינוס", "bank", shekels(2_000), AssetKind.LIABILITY, true, LocalDate.of(2026, 10, 20))

    val donations = listOf(
        Donation("don-1", LocalDate.of(2026, 9, 14), shekels(1_800), "קופת העיר", submittedForTaxRefund = true),
        Donation("don-2", LocalDate.of(2026, 10, 2), shekels(500), "יד שרה"),
        Donation("don-old", LocalDate.of(2026, 6, 20), shekels(300), "בית כנסת"),
    )
    /** Counting from September, with the One Zero portfolio as the "fund" asset and 70,000 deposited before. */
    val tithe = TitheSettings(YearMonth.of(2026, 9), opening = shekels(250), portfolioAssetId = "asset-fund", depositsBefore = shekels(70_000))

    /** Made-up charges: parking and energy, free, a second year, and one from the old sheet without a date. */
    val charges = listOf(
        CarCharge("charge-1", 2026, LocalDate.of(2026, 10, 12), 2, BigDecimal("1.05"), BigDecimal("40.125"), shekels(12), "חניון לדוגמה"),
        CarCharge("charge-2", 2026, LocalDate.of(2026, 9, 3), 1, BigDecimal.ZERO, BigDecimal("30"), place = "בית"),
        CarCharge("charge-3", 2025, LocalDate.of(2025, 12, 30), 1, BigDecimal("0.6"), BigDecimal("50")),
        CarCharge("charge-old", 2026, null, 7, BigDecimal("0.5"), BigDecimal("20"), source = ChargeSource.SHEET),
    )

    /** Made-up portfolio: one open long-term holding, one closed trade, flows both ways, ledger lines, a chomesh payment. */
    val trades = listOf(
        Trade("trade-open", "ETF1", TradeKind.LONG_TERM, LocalDate.of(2026, 2, 3), Usd(400_000), BigDecimal("10"),
            buyFees = Usd(1_000), reason = "תעודת סל", stopLoss = BigDecimal("35.5")),
        Trade("trade-sold", "STK1", TradeKind.TRADING, LocalDate.of(2026, 3, 4), Usd(250_000), BigDecimal("12.5"),
            sale = Trade.Sale(LocalDate.of(2026, 3, 20), Usd(275_000), Usd(800), shekels(60), BigDecimal("3.61"))),
    )
    val investFlows = listOf(
        CashFlow("flow-in", LocalDate.of(2026, 1, 15), shekels(20_000), Usd(550_000)),
        CashFlow("flow-out", LocalDate.of(2026, 6, 1), shekels(-3_000), Usd(-85_000)),
    )
    val investEvents = listOf(
        AccountEvent("event-dividend", LocalDate.of(2026, 4, 30), AccountEventKind.DIVIDEND, Money(4_250), "ETF1"),
        AccountEvent("event-fee", LocalDate.of(2026, 5, 1), AccountEventKind.SUBSCRIPTION_FEE, Money(-2_500)),
    )
    val chomeshPayments = listOf(ChomeshPayment("chomesh-1", LocalDate.of(2026, 7, 1), shekels(150)))
    val investQuote = InvestmentQuote(
        LocalDate.of(2026, 10, 20), mapOf("ETF1" to BigDecimal("44.12")), Usd(12_345), BigDecimal("3.4"),
        mapOf("SPY" to mapOf(LocalDate.of(2026, 1, 15) to BigDecimal("500.25"))),
    )

    /** Made-up current accounts: a positive balance with a credit rate, an overdraft within the line, and one past the line. */
    val bankAccounts = listOf(
        BankAccount(
            "acct-positive", "עו\"ש דנה", shekels(12_500), LocalDate.of(2026, 10, 20),
            creditLine = shekels(5_000), overdraftRatePercent = BigDecimal("8.5"), creditRatePercent = BigDecimal("0.1"),
        ),
        BankAccount(
            "acct-overdraft", "עו\"ש משותף", Money(-250_000), LocalDate.of(2026, 10, 18),
            creditLine = shekels(5_000), overdraftRatePercent = BigDecimal("6.25"),
        ),
        BankAccount(
            "acct-over-limit", "עו\"ש נוסף", Money(-800_000), LocalDate.of(2026, 10, 15),
            creditLine = shekels(5_000), overdraftRatePercent = BigDecimal("9"),
        ),
    )

    /** Made-up policies: health for two people with a renewal date, and car cover with an empty note. */
    val insurancePolicies = listOf(
        InsurancePolicy(
            "ins-health", InsuranceKind.HEALTH, "הראל לדוגמה", "בריאות דנה",
            listOf("דנה", "ילד 1"), shekels(180),
            setOf(Coverage.SURGERY_ABROAD, Coverage.SURGERY_ISRAEL, Coverage.DRUGS_OUTSIDE_BASKET),
            LocalDate.of(2027, 3, 1), LocalDate.of(2026, 10, 20),
            note = "פוליסה מומצאת",
        ),
        InsurancePolicy(
            "ins-car", InsuranceKind.CAR_COMPREHENSIVE, "ביטוח ישיר לדוגמה", "רכב",
            listOf("דנה"), shekels(220),
            setOf(Coverage.CAR_DAMAGE, Coverage.CAR_THIRD_PARTY),
            renewsOn = null, lastUpdated = LocalDate.of(2026, 9, 1),
            note = "",
        ),
    )

    val filled = MoneyData(
        householdReady = true,
        cards = listOf(visa, max),
        items = MoneyItems(
            incomes = listOf(salary),
            fixedExpenses = listOf(rent, carInsurance),
            subscriptions = listOf(netflix, chatGpt),
            variableBudgets = listOf(food, fuel),
            installments = listOf(fridge),
            periodicBudgets = listOf(holidays),
            debts = listOf(studyLoan),
            savings = listOf(pension),
        ),
        assets = listOf(checking, oldFund, overdraft),
        categories = defaultCategories(),
    )

    val empty = MoneyData(householdReady = true, categories = defaultCategories())

    val rate: BigDecimal = BigDecimal("3.72")
}

class FakeMoneyRepository(initial: MoneyData = MoneyData(householdReady = true)) : MoneyRepository {
    val data = MutableStateFlow(initial)
    val saved = mutableListOf<MoneyEntry>()
    val deleted = mutableListOf<Pair<MoneyCollection, String>>()
    val savedCategoryBatches = mutableListOf<List<Category>>()

    override fun observe(): Flow<MoneyData> = data

    override suspend fun save(entry: MoneyEntry) {
        saved += entry
    }

    override suspend fun delete(collection: MoneyCollection, id: String) {
        deleted += collection to id
    }

    override suspend fun saveCategories(categories: List<Category>) {
        savedCategoryBatches += categories
        data.value = data.value.copy(categories = data.value.categories + categories)
    }
}
