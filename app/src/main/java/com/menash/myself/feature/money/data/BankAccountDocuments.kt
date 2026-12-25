package com.menash.myself.feature.money.data

import com.menash.myself.feature.money.domain.BankAccount
import java.math.BigDecimal
import java.time.LocalDate

/** bankAccounts/{id}: rates are plain text ("6.25", "0") so nothing is rounded on the way. */
internal object BankAccountDocuments {
    fun encode(account: BankAccount): Map<String, Any> = mapOf(
        "name" to account.name,
        "balance" to account.balance.agorot,
        "creditLine" to account.creditLine.agorot,
        "asOf" to account.asOf.toString(),
        "overdraftRatePercent" to account.overdraftRatePercent.toPlainString(),
        "creditRatePercent" to account.creditRatePercent.toPlainString(),
    )

    fun account(id: String, doc: MoneyDoc): BankAccount = BankAccount(
        id = id,
        name = doc.string("name"),
        balance = doc.money("balance"),
        asOf = LocalDate.parse(doc.string("asOf")),
        creditLine = doc.money("creditLine"),
        overdraftRatePercent = BigDecimal(doc.string("overdraftRatePercent")),
        creditRatePercent = BigDecimal(doc.string("creditRatePercent")),
    )
}
