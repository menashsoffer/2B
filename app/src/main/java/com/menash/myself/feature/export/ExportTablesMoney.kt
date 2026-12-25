package com.menash.myself.feature.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.export.ExportCell
import com.menash.myself.core.export.ExportSheet
import com.menash.myself.feature.money.domain.Currency
import com.menash.myself.feature.money.domain.Donation
import com.menash.myself.feature.money.domain.Frequency
import com.menash.myself.feature.money.domain.amountFor
import com.menash.myself.feature.money.domain.chargeYears
import com.menash.myself.feature.money.domain.monthlyReserve
import java.math.BigDecimal
import java.time.YearMonth

private val planHeader = listOf("סוג", "שם", "סכום", "מטבע", "תדירות", "קטגוריה", "כרטיס")
private val installmentHeader = listOf("שם", "סכום כולל", "מספר תשלומים", "חודש ראשון", "כרטיס")
private val debtHeader = listOf("נושה", "יתרה", "נכון לתאריך", "ריבית שנתית באחוזים", "תשלומים שנותרו", "תשלום חודשי")
private val bankHeader = listOf("שם", "יתרה", "נכון לתאריך", "מסגרת", "ריבית על המינוס באחוזים", "ריבית זכות באחוזים")
private val savingsHeader = listOf("סוג", "שם", "יתרה", "הפקדה חודשית", "עודכן בתאריך")
private val donationHeader = listOf("תאריך", "ארגון", "סכום", "הוגש להחזר מס")
private val closedHeader = listOf("חודש", "הכנסות", "הוצאות", "הפרש")
private val chargeHeader = listOf("שנה", "תאריך", "חניון", "מחיר לקוט״ש", "קוט״ש", "חשמל", "חניה", "סך הכול")

internal fun planSheet(input: ExportInput): ExportSheet? {
    val month = YearMonth.from(input.today)
    val items = input.money.items
    val rows = buildList {
        items.incomes.forEach { income ->
            add(planRow(KIND_INCOME, income.name, amountFor(income, month), Currency.ILS, null, null, null, input))
        }
        items.fixedExpenses.forEach { item ->
            add(planRow(KIND_FIXED, item.name, amountFor(item, month), Currency.ILS, item.frequency, item.categoryId, item.card?.name, input))
        }
        items.subscriptions.forEach { item ->
            add(planRow(KIND_SUBSCRIPTION, item.name, amountFor(item, month), item.currency, item.frequency, item.categoryId, item.card?.name, input))
        }
        items.variableBudgets.forEach { item ->
            add(planRow(KIND_VARIABLE, item.name, amountFor(item, month), Currency.ILS, null, item.categoryId, item.card?.name, input))
        }
        items.periodicBudgets.forEach { item ->
            val inForce = if (item.yearStartMonth <= month) monthlyReserve(item) else null
            add(planRow(KIND_PERIODIC, item.name, inForce, Currency.ILS, null, item.categoryId, null, input))
        }
    }
    return sheet("תכנון", planHeader, rows)
}

private fun planRow(
    kind: String,
    name: String,
    inForce: Money?,
    currency: Currency,
    frequency: Frequency?,
    categoryId: String?,
    cardName: String?,
    input: ExportInput,
): List<ExportCell?> = listOf(
    text(kind),
    text(name),
    planAmount(inForce, currency),
    text(currencyCode(currency)),
    frequency?.let { text(frequencyWord(it)) },
    categoryName(categoryId, input),
    textOrNull(cardName),
)

/** Shekel amounts stay [ExportCell.Amount]. A dollar subscription is a [ExportCell.Number] of its minor units. */
internal fun planAmount(inForce: Money?, currency: Currency): ExportCell? = when {
    inForce == null -> null
    currency == Currency.USD -> number(BigDecimal.valueOf(inForce.agorot, 2))
    else -> amount(inForce)
}

private fun categoryName(categoryId: String?, input: ExportInput): ExportCell.Text? =
    categoryId?.let { id -> input.money.categories.firstOrNull { it.id == id }?.name }?.let(::text)

internal fun installmentsSheet(input: ExportInput): ExportSheet? = sheet(
    "תשלומים",
    installmentHeader,
    input.money.items.installments.map { purchase ->
        listOf(
            text(purchase.name),
            amount(purchase.total),
            number(purchase.numberOfPayments),
            monthText(purchase.firstMonth),
            textOrNull(purchase.card?.name),
        )
    },
)

internal fun debtsSheet(input: ExportInput): ExportSheet? = sheet(
    "חובות",
    debtHeader,
    input.money.items.debts.map { debt ->
        listOf(
            text(debt.creditor),
            amount(debt.balance),
            date(debt.asOf),
            number(debt.annualInterestPercent),
            number(debt.remainingPayments),
            amount(debt.monthlyPayment),
        )
    },
)

internal fun bankAccountsSheet(input: ExportInput): ExportSheet? = sheet(
    "חשבונות עו״ש",
    bankHeader,
    input.money.bankAccounts.map { account ->
        listOf(
            text(account.name),
            amount(account.balance),
            date(account.asOf),
            amount(account.creditLine),
            number(account.overdraftRatePercent),
            number(account.creditRatePercent),
        )
    },
)

internal fun savingsSheet(input: ExportInput): ExportSheet? {
    val rows = buildList {
        input.money.items.savings.forEach { saving ->
            add(listOf(text(KIND_SAVING), text(saving.name), amount(saving.accumulated), amount(saving.monthlyDeposit), null))
        }
        input.money.assets.forEach { asset ->
            add(listOf(text(assetKindWord(asset.kind)), text(asset.name), amount(asset.balance), null, date(asset.lastUpdated)))
        }
        input.money.pensionFunds.forEach { fund ->
            add(listOf(text(fundKindWord(fund.kind)), text(fund.provider), amount(fund.value), amount(fund.monthlyDeposit), date(fund.lastUpdated)))
        }
    }
    return sheet("חסכונות ונכסים", savingsHeader, rows)
}

internal fun donationsSheet(input: ExportInput): ExportSheet? = sheet(
    "תרומות",
    donationHeader,
    input.money.donations.sortedWith(compareByDescending<Donation> { it.date }.thenBy { it.id }).map { donation ->
        listOf(date(donation.date), text(donation.organisation), amount(donation.amount), text(yesNo(donation.submittedForTaxRefund)))
    },
)

internal fun closedMonthsSheet(input: ExportInput): ExportSheet? = sheet(
    "חודשים סגורים",
    closedHeader,
    input.money.closedMonths.sortedByDescending { it.month }.map { closed ->
        val income = closed.snapshot.actualIncomes
        val expenses = closed.snapshot.actualExpenses
        listOf(
            monthText(closed.month),
            amount(income),
            amount(expenses),
            amount(Money(Math.subtractExact(income.agorot, expenses.agorot))),
        )
    },
)

internal fun chargesSheet(input: ExportInput): ExportSheet? = sheet(
    "טעינות רכב",
    chargeHeader,
    chargeYears(input.money.charges).flatMap { it.charges }.map { charge ->
        listOf(
            number(charge.year),
            charge.date?.let(::date),
            textOrNull(charge.place),
            number(charge.pricePerKwh),
            number(charge.kwh),
            amount(charge.energy),
            amount(charge.parking),
            amount(charge.total),
        )
    },
)
