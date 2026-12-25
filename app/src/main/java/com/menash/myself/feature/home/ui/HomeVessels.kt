package com.menash.myself.feature.home.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.HeroCard
import com.menash.myself.core.designsystem.component.LiquidVessel
import com.menash.myself.core.designsystem.component.MoneyFormatter
import com.menash.myself.feature.hours.domain.MonthHours
import com.menash.myself.feature.hours.ui.hoursText
import com.menash.myself.feature.hours.ui.signedHours

/**
 * The money of the month. With a current budget the liquid is what is left of it, so it drains as money is
 * spent. Before that there is nothing to measure, and the plain card stays.
 */
@Composable
internal fun MoneyVessel(state: HomeUiState, onOpen: () -> Unit) {
    val left = state.moneyLeftForCurrent
    val budget = state.moneyCurrentBudget
    if (left != null && budget != null && budget.isPositive()) {
        LiquidVessel(
            level = left.agorot / budget.agorot.toFloat(),
            label = stringResource(R.string.status_left_for_current),
            value = MoneyFormatter.format(left),
            detail = stringResource(R.string.home_money_of_budget, MoneyFormatter.format(budget)),
            splashKey = left,
            height = 216.dp,
            onClick = onOpen,
            modifier = Modifier.testTag("home_money_vessel"),
        )
        return
    }
    val surplus = state.moneySurplus
    HeroCard(
        label = stringResource(R.string.nav_money),
        message = stringResource(
            when {
                left != null -> R.string.status_left_for_current
                surplus != null -> R.string.home_money_planned
                else -> R.string.home_money_message
            },
        ),
        value = (left ?: surplus)?.let { MoneyFormatter.format(it) },
        onClick = onOpen,
    )
}

/** The hours of the month, filling up to the target. */
@Composable
internal fun HoursVessel(month: MonthHours, onOpen: () -> Unit) {
    LiquidVessel(
        level = if (month.target > 0) (month.credited / month.target).toFloat() else 0f,
        label = stringResource(R.string.hours_vessel_label),
        value = hoursText(month.credited),
        detail = stringResource(R.string.home_hours_detail, hoursText(month.target), signedHours(month.balance)),
        splashKey = month.credited,
        height = 184.dp,
        onClick = onOpen,
        modifier = Modifier.testTag("home_hours_vessel"),
    )
}
