package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.BankAccount
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** The account sheet as typed. [overdraft] marks the balance as below zero, so the number field stays positive. */
data class BankAccountDraft(
    val id: String? = null,
    val name: String = "",
    val balance: String = "",
    val overdraft: Boolean = false,
    val asOf: LocalDate,
    val creditLine: String = "",
    val overdraftRate: String = "",
    val creditRate: String = "",
)

enum class BankAccountField { NAME, BALANCE, CREDIT_LINE, OVERDRAFT_RATE, CREDIT_RATE }

fun bankAccountDraftOf(account: BankAccount) = BankAccountDraft(
    id = account.id,
    name = account.name,
    balance = amountText(Money(Math.absExact(account.balance.agorot))),
    overdraft = account.balance.agorot < 0,
    asOf = account.asOf,
    creditLine = account.creditLine.takeIf { it.isPositive() }?.let(::amountText).orEmpty(),
    overdraftRate = account.overdraftRatePercent.plainRate(),
    creditRate = account.creditRatePercent.plainRate(),
)

private fun BigDecimal.plainRate(): String = if (signum() == 0) "" else stripTrailingZeros().toPlainString()

/** "6.25" or "6.25%" to a percent; empty is 0. Null when not a number in 0..100 (firestore.rules keeps 4 decimals). */
internal fun parseRate(text: String): BigDecimal? {
    val cleaned = text.trim().removeSuffix("%").trim()
    if (cleaned.isEmpty()) return BigDecimal.ZERO
    val value = cleaned.toBigDecimalOrNull() ?: return null
    if (value.signum() < 0 || value > BigDecimal(100)) return null
    return if (value.scale() > 4) value.setScale(4, RoundingMode.HALF_UP) else value
}

/** The first field that does not parse, or null when the draft makes an account. */
fun invalidField(draft: BankAccountDraft): BankAccountField? = when {
    draft.name.isBlank() || draft.name.trim().length > 80 -> BankAccountField.NAME
    parseAmount(draft.balance) == null -> BankAccountField.BALANCE
    draft.creditLine.isNotBlank() && parseAmount(draft.creditLine) == null -> BankAccountField.CREDIT_LINE
    parseRate(draft.overdraftRate) == null -> BankAccountField.OVERDRAFT_RATE
    parseRate(draft.creditRate) == null -> BankAccountField.CREDIT_RATE
    else -> null
}

fun buildBankAccount(draft: BankAccountDraft, newId: () -> String): BankAccount? {
    if (invalidField(draft) != null) return null
    val amount = parseAmount(draft.balance) ?: return null
    return BankAccount(
        id = draft.id ?: newId(),
        name = draft.name.trim(),
        balance = if (draft.overdraft) Money(Math.negateExact(amount.agorot)) else amount,
        asOf = draft.asOf,
        creditLine = draft.creditLine.takeIf { it.isNotBlank() }?.let(::parseAmount) ?: Money.ZERO,
        overdraftRatePercent = parseRate(draft.overdraftRate) ?: return null,
        creditRatePercent = parseRate(draft.creditRate) ?: return null,
    )
}
