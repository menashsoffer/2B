package com.menash.myself.feature.update

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.money.domain.AccountEvent
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.CashFlow
import com.menash.myself.feature.money.domain.ChomeshPayment
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.InvestmentData
import com.menash.myself.feature.money.domain.InvestmentQuote
import com.menash.myself.feature.money.domain.Trade
import java.time.LocalDate

/** The rows that differ from what is stored. [replaced] of them already exist and will change. */
data class Changes<T>(val write: List<T> = emptyList(), val replaced: Int = 0) {
    val added: Int get() = write.size - replaced
}

data class UpdatePlan(
    val charges: Changes<CarCharge> = Changes(),
    val days: Changes<WorkDay> = Changes(),
    /** Null when the settings stay as they are. */
    val settings: HoursSettings? = null,
    val investments: InvestmentChanges = InvestmentChanges(),
    val policies: Changes<InsurancePolicy> = Changes(),
) {
    val isEmpty: Boolean
        get() = charges.write.isEmpty() && days.write.isEmpty() && settings == null && investments.isEmpty && policies.write.isEmpty()
    val chargesTotal: Money get() = charges.write.fold(Money.ZERO) { sum, charge -> sum + charge.total }
}

/** Opening the same file twice plans nothing the second time. */
fun planUpdate(
    file: UpdateFile,
    charges: List<CarCharge>,
    days: Map<LocalDate, WorkDay>,
    settings: HoursSettings,
    investments: InvestmentData = InvestmentData(),
    policies: List<InsurancePolicy> = emptyList(),
): UpdatePlan = UpdatePlan(
    charges = changes(file.charges, charges.associateBy { it.id }) { it.id },
    days = changes(file.days, days) { it.date },
    settings = file.settings?.takeIf { it != settings },
    investments = InvestmentChanges(
        trades = changes(file.investments.trades, investments.trades.associateBy { it.id }) { it.id },
        flows = changes(file.investments.flows, investments.flows.associateBy { it.id }) { it.id },
        events = changes(file.investments.events, investments.events.associateBy { it.id }) { it.id },
        payments = changes(file.investments.payments, investments.payments.associateBy { it.id }) { it.id },
        quote = file.investments.quote?.takeIf { it != investments.quote },
    ),
    policies = changes(file.policies, policies.associateBy { it.id }) { it.id },
)

/** Portfolio rows that differ from what is stored. Rows missing from the file are kept, never deleted. */
data class InvestmentChanges(
    val trades: Changes<Trade> = Changes(),
    val flows: Changes<CashFlow> = Changes(),
    val events: Changes<AccountEvent> = Changes(),
    val payments: Changes<ChomeshPayment> = Changes(),
    val quote: InvestmentQuote? = null,
) {
    val rows: Int get() = trades.write.size + flows.write.size + events.write.size + payments.write.size
    val replaced: Int get() = trades.replaced + flows.replaced + events.replaced + payments.replaced
    val isEmpty: Boolean get() = rows == 0 && quote == null
}

private fun <K, T> changes(incoming: List<T>, stored: Map<K, T>, key: (T) -> K): Changes<T> {
    val write = incoming.filter { stored[key(it)] != it }
    return Changes(write, write.count { key(it) in stored })
}
