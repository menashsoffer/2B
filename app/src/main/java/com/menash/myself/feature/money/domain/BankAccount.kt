package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import java.math.BigDecimal
import java.time.LocalDate

/**
 * A current account (עו"ש). Unlike [Asset], [balance] may be negative: below zero is an overdraft (מינוס).
 * [asOf] is the day the balance was read, so the screen can say how fresh it is.
 * [creditLine] is the approved overdraft limit (מסגרת), zero when there is none.
 * Rates are annual percents: [overdraftRatePercent] is charged on the overdraft, [creditRatePercent] is paid on a positive balance.
 */
data class BankAccount(
    val id: String,
    val name: String,
    val balance: Money,
    val asOf: LocalDate,
    val creditLine: Money = Money.ZERO,
    val overdraftRatePercent: BigDecimal = BigDecimal.ZERO,
    val creditRatePercent: BigDecimal = BigDecimal.ZERO,
) {
    init {
        requireId(id)
        require(name.isNotBlank()) { "name must not be blank" }
        require(creditLine >= Money.ZERO) { "creditLine must not be negative" }
        require(overdraftRatePercent in RATE_RANGE) { "overdraftRatePercent must be 0..100" }
        require(creditRatePercent in RATE_RANGE) { "creditRatePercent must be 0..100" }
    }

    private companion object {
        val RATE_RANGE = BigDecimal.ZERO..BigDecimal(100)
    }
}
