package com.menash.myself.feature.money.data

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.MoneySamples
import com.menash.myself.feature.money.domain.AmountChange
import com.menash.myself.feature.money.domain.AmountHistory
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.feature.money.domain.Category
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.ExpenseClass
import com.menash.myself.feature.money.domain.Income
import com.menash.myself.feature.money.domain.defaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import com.menash.myself.feature.money.domain.TitheSettings
import java.time.YearMonth

/** Every stored type survives encode then decode unchanged, cards resolved by id. */
class MoneyDocumentsTest {

    @Test
    fun averagesSettingsRoundTripAndDefault() {
        val month = java.time.YearMonth.of(2025, 6)
        listOf(null, month).forEach { from ->
            val entry = MoneyEntry.AveragesSettingsEntry(from)
            assertEquals(entry, MoneyDocuments.decode(MoneyCollection.AVERAGES_SETTINGS, "settings", MoneyDocuments.encode(entry)))
        }
    }

    @Test
    fun legacyFuelCategoryKeepsItsIdAndCustomNames() {
        fun decoded(id: String, name: String): Category {
            val entry = MoneyEntry.CategoryEntry(Category(id, name, ExpenseClass.CURRENT))
            return (roundTrip(entry) as MoneyEntry.CategoryEntry).value
        }
        assertEquals(defaultCategories().single { it.id == "current-3" }, decoded("current-3", "דלק"))
        assertEquals("טעינה בבית", decoded("current-3", "טעינה בבית").name)
        assertEquals("דלק", decoded("custom", "דלק").name)
    }

    private val cards = MoneySamples.filled.cards.associateBy { it.id }

    private fun roundTrip(entry: MoneyEntry): MoneyEntry =
        MoneyDocuments.decode(entry.collection, entry.id, MoneyDocuments.encode(entry), cards)

    private fun assertRoundTrip(entry: MoneyEntry) = assertEquals(entry, roundTrip(entry))

    @Test
    fun card() = MoneySamples.filled.cards.forEach { assertRoundTrip(MoneyEntry.CardEntry(it)) }

    @Test
    fun income_keepsTitheRateAndHistory() {
        val income = MoneySamples.salary.copy(
            amounts = AmountHistory(
                changes = listOf(
                    AmountChange(YearMonth.of(2026, 3), Money(1_900_000)),
                    AmountChange(YearMonth.of(2026, 1), Money(1_800_000)),
                ),
                overrides = mapOf(YearMonth.of(2026, 4) to Money(0), YearMonth.of(2026, 2) to Money(2_000_050)),
            ),
        )
        val decoded = roundTrip(MoneyEntry.IncomeEntry(income)) as MoneyEntry.IncomeEntry
        assertEquals(income.titheRate, decoded.value.titheRate)
        assertEquals(income.amounts.changes.toSet(), decoded.value.amounts.changes.toSet())
        assertEquals(income.amounts.overrides, decoded.value.amounts.overrides)
    }

    @Test
    fun fixedExpenses_monthlyAndYearlyWithCardClassAndCategory() {
        assertRoundTrip(MoneyEntry.FixedExpenseEntry(MoneySamples.rent))
        assertRoundTrip(MoneyEntry.FixedExpenseEntry(MoneySamples.carInsurance))
    }

    @Test
    fun subscriptions_ilsAndUsd() {
        assertRoundTrip(MoneyEntry.SubscriptionEntry(MoneySamples.netflix))
        assertRoundTrip(MoneyEntry.SubscriptionEntry(MoneySamples.chatGpt))
    }

    @Test
    fun variableBudgets() {
        assertRoundTrip(MoneyEntry.VariableBudgetEntry(MoneySamples.food))
        assertRoundTrip(MoneyEntry.VariableBudgetEntry(MoneySamples.fuel))
    }

    @Test
    fun installment() = assertRoundTrip(MoneyEntry.InstallmentEntry(MoneySamples.fridge))

    @Test
    fun periodicBudget() = assertRoundTrip(MoneyEntry.PeriodicBudgetEntry(MoneySamples.holidays))

    @Test
    fun debt_keepsInterestExactly() {
        assertRoundTrip(MoneyEntry.DebtEntry(MoneySamples.studyLoan))
        val withInterest = MoneySamples.studyLoan.copy(annualInterestPercent = java.math.BigDecimal("4.25"))
        assertRoundTrip(MoneyEntry.DebtEntry(withInterest))
    }

    @Test
    fun saving_withAndWithoutMaturity() {
        assertRoundTrip(MoneyEntry.SavingEntry(MoneySamples.pension))
        assertRoundTrip(MoneyEntry.SavingEntry(MoneySamples.pension.copy(maturity = null)))
        assertRoundTrip(MoneyEntry.SavingEntry(MoneySamples.pension.copy(startMonth = java.time.YearMonth.of(2026, 1))))
    }

    @Test
    fun assets_assetAndLiability() {
        MoneySamples.filled.assets.forEach { assertRoundTrip(MoneyEntry.AssetEntry(it)) }
    }

    @Test
    fun categories_allDefaultsAndACustomOne() {
        defaultCategories().forEach { assertRoundTrip(MoneyEntry.CategoryEntry(it)) }
        assertRoundTrip(MoneyEntry.CategoryEntry(Category("c1b2", "ספרים", ExpenseClass.PERIODIC)))
    }

    @Test
    fun goals_withAndWithoutAMonthlyCost() {
        assertRoundTrip(MoneyEntry.GoalEntry(MoneySamples.trip))
        assertRoundTrip(MoneyEntry.GoalEntry(MoneySamples.car))
    }

    @Test
    fun donationsAndMaaserSettings() {
        MoneySamples.donations.forEach { assertRoundTrip(MoneyEntry.DonationEntry(it)) }
        assertRoundTrip(MoneyEntry.TitheEntry(MoneySamples.tithe))
        assertRoundTrip(MoneyEntry.TitheEntry(TitheSettings(java.time.YearMonth.of(2026, 1))))
    }

    @Test
    fun closedMonth_storedUnderItsMonth() {
        val month = java.time.YearMonth.of(2026, 9)
        val closed = com.menash.myself.feature.money.domain.ClosedMonth(
            month, com.menash.myself.feature.money.domain.MonthSnapshot(month, Money(1_500_000), Money(1_200_000)),
            mapOf("food" to Money(300_000)), emptyMap(), mapOf("asset-bank" to Money(2_000_000)), emptyMap(),
            java.time.LocalDate.of(2026, 10, 2),
        )
        val entry = MoneyEntry.ClosedMonthEntry(closed)
        assertEquals("2026-09", entry.id)
        assertRoundTrip(entry)
    }

    @Test
    fun bankAccount_keepsNegativeBalanceAndRate() {
        val account = BankAccount(
            "acct-overdraft", "עו\"ש דנה", Money(-250_000), java.time.LocalDate.of(2026, 10, 18),
            creditLine = Money(500_000), overdraftRatePercent = java.math.BigDecimal("6.25"),
        )
        val entry = MoneyEntry.BankAccountEntry(account)
        assertRoundTrip(entry)
        val encoded = MoneyDocuments.encode(entry)
        assertEquals(-250_000L, encoded["balance"])
        assertEquals("6.25", encoded["overdraftRatePercent"])
        assertFalse("the document id is not stored in the body", "id" in encoded)
    }

    @Test
    fun insurancePolicy_roundTripsTwoPeopleAndThreeCoverages() {
        val policy = InsurancePolicy(
            "ins-health", InsuranceKind.HEALTH, "הראל לדוגמה", "בריאות דנה",
            listOf("דנה", "ילד 1"), Money(18_000),
            setOf(Coverage.DRUGS_OUTSIDE_BASKET, Coverage.SURGERY_ISRAEL, Coverage.SURGERY_ABROAD),
            java.time.LocalDate.of(2027, 3, 1), java.time.LocalDate.of(2026, 10, 20),
            note = "פוליסה מומצאת",
        )
        val entry = MoneyEntry.InsurancePolicyEntry(policy)
        assertRoundTrip(entry)
        val encoded = MoneyDocuments.encode(entry)
        assertEquals(listOf("SURGERY_ISRAEL", "SURGERY_ABROAD", "DRUGS_OUTSIDE_BASKET"), encoded["coverages"])
        assertEquals(1L, encoded["v"])
        assertFalse("the document id is not stored in the body", "id" in encoded)
    }

    @Test
    fun insurancePolicy_unknownKindBecomesOther() {
        val encoded = MoneyDocuments.encode(MoneyEntry.InsurancePolicyEntry(MoneySamples.insurancePolicies[0]))
        val decoded = MoneyDocuments.decode(
            MoneyCollection.INSURANCE_POLICIES, "ins-health", encoded + ("kind" to "HACKED"),
        ) as MoneyEntry.InsurancePolicyEntry
        assertEquals(InsuranceKind.OTHER, decoded.value.kind)
    }

    @Test
    fun insurancePolicy_unknownCoverageIsDropped() {
        val encoded = MoneyDocuments.encode(MoneyEntry.InsurancePolicyEntry(MoneySamples.insurancePolicies[0]))
        val decoded = MoneyDocuments.decode(
            MoneyCollection.INSURANCE_POLICIES,
            "ins-health",
            encoded + ("coverages" to listOf("SURGERY_ISRAEL", "HACKED", "SURGERY_ABROAD")),
        ) as MoneyEntry.InsurancePolicyEntry
        assertEquals(setOf(Coverage.SURGERY_ISRAEL, Coverage.SURGERY_ABROAD), decoded.value.coverages)
    }

    @Test
    fun pensionFunds_feesKeepTheirDecimals() {
        val fund = com.menash.myself.feature.money.domain.PensionFund(
            "fund-1", com.menash.myself.feature.money.domain.FundKind.HISHTALMUT, "מיטב", Money(12_000_000), Money(9_500_000),
            Money(150_000), java.math.BigDecimal("0.53"), java.math.BigDecimal("0"), java.time.LocalDate.of(2020, 3, 1),
            java.time.LocalDate.of(2026, 10, 1),
        )
        assertRoundTrip(MoneyEntry.PensionFundEntry(fund))
        assertRoundTrip(MoneyEntry.PensionFundEntry(fund.copy(openedOn = null)))
        assertEquals("0.53", MoneyDocuments.encode(MoneyEntry.PensionFundEntry(fund))["feeOnBalance"])
    }

    @Test(expected = IllegalArgumentException::class)
    fun maaserSettings_onlyUnderItsOwnId() {
        MoneyDocuments.decode(MoneyCollection.TITHE, "other", MoneyDocuments.encode(MoneyEntry.TitheEntry(MoneySamples.tithe)))
    }

    @Test
    fun amountsAreStoredAsAgorotLongs() {
        val encoded = MoneyDocuments.encode(MoneyEntry.InstallmentEntry(MoneySamples.fridge))
        assertEquals(600_000L, encoded["total"])
        assertEquals("2026-10", encoded["firstMonth"])
        assertEquals("card-visa", encoded["cardId"])
        assertFalse("the document id is not stored in the body", "id" in encoded)
    }

    @Test
    fun firestoreDoublesAndIntsAreAccepted() {
        val decoded = MoneyDocuments.decode(
            MoneyCollection.CARDS, "c1", mapOf("name" to "ישראכרט", "billingDay" to 15.0),
        ) as MoneyEntry.CardEntry
        assertEquals(15, decoded.value.billingDay)
    }

    @Test
    fun unknownCardIdDecodesToNoCard() {
        val encoded = MoneyDocuments.encode(MoneyEntry.VariableBudgetEntry(MoneySamples.food))
        val decoded = MoneyDocuments.decode(MoneyCollection.VARIABLE_BUDGETS, "var-food", encoded, emptyMap())
            as MoneyEntry.VariableBudgetEntry
        assertNull(decoded.value.card)
    }

    @Test
    fun malformedDocumentThrowsIllegalArgument() {
        assertThrows(IllegalArgumentException::class.java) {
            MoneyDocuments.decode(MoneyCollection.INCOMES, "inc", mapOf("amounts" to emptyMap<String, Any>()))
        }
        assertThrows(IllegalArgumentException::class.java) {
            MoneyDocuments.decode(MoneyCollection.CARDS, "c", mapOf("name" to "x", "billingDay" to 40L))
        }
    }

    @Test
    fun missingHistoryIsAnEmptyHistory() {
        val decoded = MoneyDocuments.decode(MoneyCollection.INCOMES, "inc", mapOf("name" to "בונוס"))
            as MoneyEntry.IncomeEntry
        assertEquals(Income("inc", "בונוס", AmountHistory(emptyList())), decoded.value)
        assertTrue(decoded.value.amounts.changes.isEmpty())
    }

    @Test
    fun seedOnlyWhenTheHouseholdHasNoCategories() {
        assertEquals(defaultCategories(), categoriesToSeed(emptyList(), defaultCategories()))
        assertEquals(defaultCategories().filter { it.id == com.menash.myself.feature.money.domain.DONATION_CATEGORY_ID }, categoriesToSeed(listOf(defaultCategories().first()), defaultCategories()))
    }
}
