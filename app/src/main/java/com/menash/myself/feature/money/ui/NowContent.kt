package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.LevelBar
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.MoneyFormatter
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.NowView
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.feature.money.domain.NowStatus
import com.menash.myself.feature.money.domain.RateLine
import com.menash.myself.feature.money.domain.RateSource
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

data class NowActions(
    val onAdd: () -> Unit = {},
    val onEdit: (BankAccount) -> Unit = {},
    val onClose: () -> Unit = {},
)

private val nowDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.yyyy")

/** A reading older than this gets its age next to the date. */
internal const val NOW_STALE_DAYS = 3L

/** Balances and interest are shown with agorot: interest lines are small sums. */
private fun exactMoney(money: Money): String = MoneyFormatter.format(money, includeAgorot = true)

internal fun BigDecimal.percentText(): String = stripTrailingZeros().let { if (it.signum() == 0) "0" else it.toPlainString() }

/**
 * How full the bar is: in credit it is full; in overdraft it is the share of the credit line still free, so it
 * drains as the overdraft grows. With an overdraft and no line it is almost empty.
 */
internal fun nowLevel(status: NowStatus, accounts: List<BankAccount>): Float {
    if (!status.overdraft.isPositive()) return 1f
    val line = accounts.fold(0L) { sum, it -> Math.addExact(sum, it.creditLine.agorot) }
    if (line <= 0L) return 0.04f
    return (status.creditLeft.agorot.toDouble() / line).toFloat().coerceIn(0.04f, 1f)
}

/** "עכשיו" full screen: the balance and the credit still free, the month's end, and what interest costs. */
@Composable
fun NowContent(view: NowView, actions: NowActions, modifier: Modifier = Modifier) {
    val status = view.status
    MoneyBack(actions.onClose)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("now_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("header") {
            MoneySubScreen(title = stringResource(R.string.now_title), onBack = actions.onClose)
        }
        if (status == null) {
            item("empty") {
                Text(stringResource(R.string.now_empty), style = AppType.body, color = MaterialTheme.appColors.textSecondary)
            }
        } else {
            item("vessel") { Balance(view, status) }
            item("month") { MonthEnd(view, status) }
            item("interest") { Interest(status) }
        }
        item("accounts") { Accounts(view.accounts, actions.onEdit) }
        item("add") {
            PrimaryButton(
                text = stringResource(R.string.now_add),
                onClick = actions.onAdd,
                modifier = Modifier.fillMaxWidth().testTag("now_add"),
            )
        }
    }
}

@Composable
private fun Balance(view: NowView, status: NowStatus) {
    val date = status.oldestAsOf.format(nowDate)
    val age = view.daysOld ?: 0
    val detail = when {
        !status.overdraft.isPositive() -> stringResource(R.string.now_in_credit)
        view.accounts.any { it.creditLine.isPositive() } -> stringResource(R.string.now_in_overdraft, exactMoney(status.creditLeft))
        else -> stringResource(R.string.now_in_overdraft_no_line)
    }
    DataCard(Modifier.testTag("now_vessel")) {
        Quiet(if (age > NOW_STALE_DAYS) stringResource(R.string.now_as_of_old, date, age) else stringResource(R.string.now_as_of, date))
        MoneyFigure(status.balance, style = AppType.number, includeAgorot = true)
        if (status.overdraft.isPositive()) LevelBar(nowLevel(status, view.accounts), color = AreaTone.Amber.color, splashKey = status.balance)
        Quiet(detail)
    }
    if (status.overLimit.isNotEmpty()) {
        val names = view.accounts.filter { it.id in status.overLimit }.joinToString(", ") { it.name }
        Chip(
            text = stringResource(R.string.now_over_limit, names),
            variant = ChipVariant.Warning,
            modifier = Modifier.padding(top = Spacing.s8).testTag("now_over_limit"),
        )
    }
}

@Composable
private fun MonthEnd(view: NowView, status: NowStatus) {
    val colors = MaterialTheme.appColors
    val end = status.expectedEnd
    MoneySurface(testTag = "now_month") {
        AmountRow(
            title = stringResource(R.string.now_expected_end),
            detail = when {
                end == null -> stringResource(R.string.now_expected_end_none)
                end.isNegative() -> stringResource(R.string.now_expected_overdraft)
                else -> stringResource(R.string.now_expected_end_detail)
            },
            amount = end?.let(::exactMoney),
            amountColor = if (end != null && end.isNegative()) colors.danger else null,
            testTag = "now_expected_end",
        )
        if (status.overdraft.isPositive()) {
            AmountRow(title = stringResource(R.string.now_overdraft), amount = exactMoney(status.overdraft), amountColor = colors.danger)
            AmountRow(title = stringResource(R.string.now_credit_left), amount = exactMoney(status.creditLeft))
        }
        view.leftForCurrent?.let { left ->
            AmountRow(
                title = stringResource(R.string.now_left_current),
                amount = formatMoney(left),
                amountColor = if (left.isNegative()) colors.danger else null,
                testTag = "now_left_current",
            )
        }
    }
}

@Composable
private fun Interest(status: NowStatus) {
    val colors = MaterialTheme.appColors
    SectionTitle(stringResource(R.string.now_interest))
    MoneySurface(modifier = Modifier.padding(top = Spacing.s8), testTag = "now_interest") {
        if (status.rates.isEmpty()) {
            AmountRow(title = stringResource(R.string.now_interest_none), amount = null)
            return@MoneySurface
        }
        AmountRow(
            title = stringResource(R.string.now_interest_month),
            detail = stringResource(R.string.now_interest_month_detail),
            amount = exactMoney(status.monthlyInterest),
            amountColor = if (status.monthlyInterest.isPositive()) colors.danger else null,
            testTag = "now_interest_month",
        )
        val first = status.rates.firstOrNull { it.monthly.isPositive() }
        // A loan at 0% costs nothing; an overdraft at 0% stays, so the missing rate is visible.
        status.rates.filter { it.source == RateSource.OVERDRAFT || it.annualPercent.signum() != 0 }.forEach { line ->
            AmountRow(
                title = line.name,
                detail = listOfNotNull(rateText(line), stringResource(R.string.now_most_expensive).takeIf { line == first }).joinToString(" · "),
                amount = exactMoney(line.monthly),
                amountColor = when {
                    line.monthly.isPositive() -> colors.danger
                    line.monthly.isNegative() -> colors.success
                    else -> null
                },
                testTag = "now_rate_${line.id}",
            )
        }
    }
}

@Composable
private fun rateText(line: RateLine): String {
    val rate = line.annualPercent.percentText()
    return when (line.source) {
        RateSource.OVERDRAFT -> stringResource(R.string.now_rate_overdraft, rate)
        RateSource.CREDIT_BALANCE -> stringResource(R.string.now_rate_credit, rate)
        RateSource.DEBT -> stringResource(R.string.now_rate_debt, rate)
    }
}

@Composable
private fun Accounts(accounts: List<BankAccount>, onEdit: (BankAccount) -> Unit) {
    if (accounts.isEmpty()) return
    val colors = MaterialTheme.appColors
    SectionTitle(stringResource(R.string.now_accounts))
    MoneySurface(modifier = Modifier.padding(top = Spacing.s8), testTag = "now_accounts") {
        accounts.forEach { account ->
            val date = account.asOf.format(nowDate)
            AmountRow(
                title = account.name,
                detail = if (account.creditLine.isPositive()) {
                    stringResource(R.string.now_account_detail_line, date, formatMoney(account.creditLine))
                } else {
                    stringResource(R.string.now_account_detail, date)
                },
                amount = exactMoney(account.balance),
                amountColor = if (account.balance.isNegative()) colors.danger else null,
                action = RowAction.Edit { onEdit(account) },
                testTag = "now_account_${account.id}",
            )
        }
    }
}
