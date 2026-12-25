package com.menash.myself.feature.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.domain.AmountChange
import com.menash.myself.feature.money.domain.AmountHistory
import com.menash.myself.feature.money.domain.Asset
import com.menash.myself.feature.money.domain.AssetKind
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.Card
import com.menash.myself.feature.money.domain.Category
import com.menash.myself.feature.money.domain.ClosedMonth
import com.menash.myself.feature.money.domain.Currency
import com.menash.myself.feature.money.domain.Debt
import com.menash.myself.feature.money.domain.Donation
import com.menash.myself.feature.money.domain.ExpenseClass
import com.menash.myself.feature.money.domain.FixedExpense
import com.menash.myself.feature.money.domain.Frequency
import com.menash.myself.feature.money.domain.FundKind
import com.menash.myself.feature.money.domain.Income
import com.menash.myself.feature.money.domain.InstallmentPurchase
import com.menash.myself.feature.money.domain.MerchantMemory
import com.menash.myself.feature.money.domain.MoneyItems
import com.menash.myself.feature.money.domain.MonthSnapshot
import com.menash.myself.feature.money.domain.PensionFund
import com.menash.myself.feature.money.domain.PeriodicBudget
import com.menash.myself.feature.money.domain.Saving
import com.menash.myself.feature.money.domain.Subscription
import com.menash.myself.feature.money.domain.VariableBudget
import com.menash.myself.feature.money.importer.ImportIds
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.RowStatus
import com.menash.myself.feature.money.importer.Source
import com.menash.myself.feature.money.importer.StatementRow
import com.menash.myself.feature.money.importer.StoredTransaction
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

object ExportTablesTestHelper {

    val today = LocalDate.of(2026, 12, 25)
    val month = YearMonth.of(2026, 12)
    val card = Card("card-demo", "ויזה דמו", 10)
    val food = Category("current-1", "מזון", ExpenseClass.CURRENT)

    fun empty() = ExportInput(MoneyData(), emptyList(), ImportMemory(), HoursData(), emptyList(), today)

    fun filled() = ExportInput(
        money = MoneyData(
            items = MoneyItems(
                incomes = listOf(income()),
                fixedExpenses = listOf(fixed()),
                subscriptions = listOf(subscription()),
                variableBudgets = listOf(variable()),
                installments = listOf(installment()),
                periodicBudgets = listOf(periodic()),
                debts = listOf(debt()),
                savings = listOf(saving()),
            ),
            assets = listOf(asset()),
            categories = listOf(food),
            donations = donations(),
            closedMonths = closedMonths(),
            pensionFunds = listOf(pension()),
            charges = charges(),
            bankAccounts = listOf(bankAccount()),
        ),
        transactions = transactions(),
        memory = ImportMemory(
            merchants = MerchantMemory(mapOf(ImportIds.merchantKey("GROCERY DEMO") to "current-1")),
            aliases = mapOf(ImportIds.merchantKey("GROCERY DEMO") to "מכולת של דנה"),
        ),
        hours = HoursData(days = hours()),
        lessons = lessons(),
        today = today,
    )

    fun history(agorot: Long, from: YearMonth = YearMonth.of(2026, 1)) =
        AmountHistory(listOf(AmountChange(from, Money(agorot))))

    fun income() = Income("inc-dana", "משכורת של דנה", history(15_000_00))
    fun fixed() = FixedExpense("fx-rent", "שכירות דמו", history(3_600_00), Frequency.YEARLY, card, java.time.Month.DECEMBER, categoryId = "current-1")
    fun subscription() = Subscription("sub-tool", "כלי דמו", history(20_00), Currency.USD, Frequency.MONTHLY, LocalDate.of(2026, 1, 12), card)
    fun variable() = VariableBudget("var-food", "מזון דמו", history(3_000_00), card, categoryId = "current-1")
    fun periodic() = PeriodicBudget("per-holidays", "current-1", "חגים דמו", Money(4_800_00), YearMonth.of(2026, 1))
    fun installment() = InstallmentPurchase("inst-fridge", "מקרר של דנה", Money(60_000), month, 6, YearMonth.of(2026, 11), card)
    fun debt() = Debt("debt-demo", "קופת דמו", Money(24_000_00), LocalDate.of(2026, 11, 30), BigDecimal("3.5"), 12, Money(2_000_00))
    fun bankAccount() = BankAccount(
        "bank-dana", "עו״ש של דנה", Money(-1_250_00), LocalDate.of(2026, 12, 20),
        Money(5_000_00), BigDecimal("8.5"), BigDecimal("0.1"),
    )
    fun saving() = Saving("save-dana", "חיסכון של דנה", Money(500_00), Money(12_000_00))
    fun asset() = Asset("asset-demo", "עובר ושב דמו", "bank", Money(8_000_00), AssetKind.ASSET, true, LocalDate.of(2026, 12, 1))
    fun pension() = PensionFund(
        "fund-demo", FundKind.PENSION, "קרן דמו", Money(50_000_00), Money(40_000_00), Money(800_00),
        BigDecimal("0.5"), BigDecimal.ZERO, LocalDate.of(2019, 3, 1), LocalDate.of(2026, 11, 15),
    )

    fun donations() = listOf(
        Donation("don-old", LocalDate.of(2026, 10, 2), Money(50_00), "קופה ישנה"),
        Donation("don-new", LocalDate.of(2026, 12, 10), Money(180_00), "עמותת דמו", submittedForTaxRefund = true),
    )

    fun closedMonths() = listOf(
        closed(YearMonth.of(2026, 10), 9_000_00, 8_000_00),
        closed(YearMonth.of(2026, 11), 10_000_00, 7_000_00),
    )

    fun closed(month: YearMonth, income: Long, expenses: Long) = ClosedMonth(
        month, MonthSnapshot(month, Money(income), Money(expenses)), emptyMap(), emptyMap(), emptyMap(), emptyMap(), month.atEndOfMonth(),
    )

    fun charges() = listOf(
        CarCharge("charge-new", 2026, LocalDate.of(2026, 12, 4), 2, BigDecimal("1.05"), BigDecimal("40.125"), Money(12_00), "חניון דמו"),
        CarCharge("charge-old", 2025, null, 1, BigDecimal("1.20"), BigDecimal("10"), Money.ZERO, "חניון ישן"),
    )

    fun hours() = mapOf(
        LocalDate.of(2026, 12, 20) to WorkDay(LocalDate.of(2026, 12, 20), DayType.VACATION),
        LocalDate.of(2026, 12, 22) to WorkDay(LocalDate.of(2026, 12, 22), DayType.WORK, manualMinutes = 90, note = "ידני"),
        LocalDate.of(2026, 12, 24) to WorkDay(
            LocalDate.of(2026, 12, 24), DayType.WORK,
            punches = listOf(Punch(LocalTime.of(8, 0), LocalTime.of(12, 0)), Punch(LocalTime.of(13, 0))),
            note = "יום של דנה",
        ),
    )

    fun lessons() = listOf(
        Lesson("les-old", "https://example.test/old", null, "ישן", LocalDate.of(2026, 12, 1), "כללי", "", LessonSource.INSTINCT, 1),
        Lesson("les-new", "https://example.test/dana", null, "שיעור של דנה", LocalDate.of(2026, 12, 21), "כסף", "לשמור קבלות", LessonSource.SELF, 2),
    )

    fun transactions() = listOf(
        line("tx-old", LocalDate.of(2026, 12, 2), "CAFE DEMO", Money(4_00), categoryId = "current-1"),
        line("tx-fx", LocalDate.of(2026, 12, 8), "FX DEMO", null, status = RowStatus.WAITING_FX),
        line("tx-new", LocalDate.of(2026, 12, 20), "GROCERY DEMO", Money(12_50)),
    )

    fun line(
        id: String,
        date: LocalDate,
        description: String,
        charge: Money?,
        source: Source = Source.MAX,
        sourceId: String = "max-0000",
        status: RowStatus = RowStatus.COUNTED,
        categoryId: String? = null,
    ) = StoredTransaction(
        StatementRow(id, source, sourceId, date, date, description, charge = charge, status = status),
        categoryId,
    )
}
