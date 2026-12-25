package com.menash.myself.feature.money.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EvStation
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.BigFigure
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.LevelBar
import com.menash.myself.core.designsystem.component.MiniColumns
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.SplitBar
import com.menash.myself.core.designsystem.component.TileGrid
import com.menash.myself.core.designsystem.component.TileSpec
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.BigPicture
import com.menash.myself.feature.money.InvestmentsView
import com.menash.myself.feature.money.domain.ChargeYear
import com.menash.myself.feature.money.domain.InsuranceSnapshot
import com.menash.myself.feature.money.progress

/** Areas with data are tiles, each with its own figure. Areas still empty wait as small icons at the end. */
@Composable
internal fun HubTiles(picture: BigPicture, actions: MoneyActions) {
    val committed = listOfNotNull(
        picture.insurance?.let { insuranceTile(it, actions.onInsurance) },
        subscriptionsTile(picture, actions.onSubscriptions),
        picture.titheBalance?.let { titheTile(it, actions.onTithe) },
        picture.charging?.let { chargingTile(it, actions.onCharging) },
    )
    if (committed.isNotEmpty()) {
        GroupTitle(stringResource(R.string.hub_committed))
        TileGrid(committed)
    }
    val going = listOfNotNull(
        picture.investments?.let { investmentsTile(it, actions.onInvestments) },
        goalTile(picture, actions.onGoals),
        picture.pension?.let { pension ->
            TileSpec(Icons.Outlined.Savings, stringResource(R.string.hub_pension), AreaTone.Blue, { MoneyFigure(pension.value, style = AppType.numberCompact) },
                stringResource(R.string.hub_pension_fee, formatMoney(pension.yearlyFee)), "money_pension_entry", actions.onPension)
        },
    )
    if (going.isNotEmpty()) {
        GroupTitle(stringResource(R.string.hub_going))
        TileGrid(going)
    }
    GroupTitle(stringResource(R.string.hub_more))
    IconGrid(
        listOfNotNull(
            Shortcut(Icons.Outlined.AccountBalance, R.string.hub_now, AreaTone.Teal, "money_now_entry", actions.onNow),
            Shortcut(Icons.Outlined.DirectionsCar, R.string.hub_car, AreaTone.Blue, "money_car_entry", actions.onCar),
            Shortcut(Icons.Outlined.EvStation, R.string.hub_charging, AreaTone.Blue, "money_charging_entry", actions.onCharging).takeIf { picture.charging == null },
            Shortcut(Icons.Outlined.Flag, R.string.hub_goals, AreaTone.Green, "money_goals_entry", actions.onGoals).takeIf { picture.goal == null },
            Shortcut(Icons.Outlined.VolunteerActivism, R.string.hub_tithe, AreaTone.Amber, "money_tithe_entry", actions.onTithe).takeIf { picture.titheBalance == null },
            Shortcut(Icons.Outlined.Savings, R.string.hub_pension, AreaTone.Blue, "money_pension_entry", actions.onPension).takeIf { picture.pension == null },
            Shortcut(Icons.Outlined.HealthAndSafety, R.string.hub_insurance, AreaTone.Pink, "money_insurance_entry", actions.onInsurance).takeIf { picture.insurance == null },
            Shortcut(Icons.Outlined.Autorenew, R.string.hub_subs, AreaTone.Teal, "money_subs_entry", actions.onSubscriptions).takeIf { !hasSubscriptions(picture) },
            Shortcut(Icons.Outlined.QueryStats, R.string.hub_invest, AreaTone.Violet, "money_investments_entry", actions.onInvestments).takeIf { picture.investments?.returns == null },
        ),
    )
}

@Composable
internal fun insuranceTile(insurance: InsuranceSnapshot, onClick: () -> Unit) = TileSpec(
    Icons.Outlined.HealthAndSafety, stringResource(R.string.hub_insurance), AreaTone.Pink,
    { MoneyFigure(insurance.monthly, style = AppType.numberCompact) },
    if (insurance.overlaps.isNotEmpty()) stringResource(R.string.hub_insurance_overlap)
    else stringResource(R.string.hub_insurance_note, insurance.byKind.sumOf { it.count }),
    "money_insurance_entry", onClick,
    { SplitBar(insurance.byKind.sortedByDescending { it.monthly.agorot }.mapIndexed { i, kind -> kind.monthly.agorot to AreaTone.Pink.shade(i) }, height = 10.dp) },
)

private fun hasSubscriptions(picture: BigPicture) = picture.subscriptions.count > 0 && picture.subscriptions.monthly != null

@Composable
private fun subscriptionsTile(picture: BigPicture, onClick: () -> Unit): TileSpec? {
    val subs = picture.subscriptions
    val monthly = subs.monthly?.takeIf { hasSubscriptions(picture) } ?: return null
    val note = if (subs.unlisted > 0) stringResource(R.string.hub_subs_unlisted, subs.unlisted) else stringResource(R.string.hub_subs_note, subs.count)
    return TileSpec(Icons.Outlined.Autorenew, stringResource(R.string.hub_subs), AreaTone.Teal, { MoneyFigure(monthly, style = AppType.numberCompact) },
        note, "money_subs_entry", onClick)
}

@Composable
private fun titheTile(balance: Money, onClick: () -> Unit) = TileSpec(
    Icons.Outlined.VolunteerActivism, stringResource(R.string.hub_tithe), AreaTone.Amber,
    { MoneyFigure(if (balance.isNegative()) Money.ZERO - balance else balance, style = AppType.numberCompact) },
    stringResource(if (balance.isPositive()) R.string.hub_tithe_owed else if (balance.isNegative()) R.string.hub_tithe_ahead else R.string.hub_tithe_settled),
    "money_tithe_entry", onClick,
)

@Composable
internal fun chargingTile(year: ChargeYear, onClick: () -> Unit) = TileSpec(
    Icons.Outlined.EvStation, stringResource(R.string.hub_charging), AreaTone.Blue, { MoneyFigure(year.total, style = AppType.numberCompact) },
    stringResource(R.string.hub_charging_note, year.charges.size, year.year), "money_charging_entry", onClick,
    if (year.months.isEmpty()) null else ({ MiniColumns(year.months.map { it.total.agorot }, AreaTone.Blue) }),
)

@Composable
internal fun investmentsTile(invest: InvestmentsView, onClick: () -> Unit): TileSpec? {
    val returns = invest.returns ?: return null
    val percent = ratioText(returns.percentIls?.abs())
    val note = percent?.let { stringResource(if (returns.profitIls.isNegative()) R.string.hub_invest_loss else R.string.hub_invest_profit, it) }.orEmpty()
    return TileSpec(Icons.Outlined.QueryStats, stringResource(R.string.hub_worth_portfolio), AreaTone.Violet,
        { MoneyFigure(returns.valueIls, style = AppType.numberCompact) }, note, "money_investments_entry", onClick,
        if (!returns.profitIls.isPositive()) null else ({
            SplitBar(listOf(returns.depositedIls.agorot to AreaTone.Violet.low, returns.profitIls.agorot to AreaTone.Violet.color), height = 10.dp)
        }))
}

@Composable
private fun goalTile(picture: BigPicture, onClick: () -> Unit): TileSpec? {
    val goal = picture.goal ?: return null
    return TileSpec(Icons.Outlined.Flag, stringResource(R.string.hub_goal_tile, goal.name), AreaTone.Green,
        { BigFigure((goal.progress * 100).toLong(), { "$it%" }, style = AppType.numberCompact) },
        stringResource(R.string.hub_goal_note, formatMoney(goal.allocated), formatMoney(goal.amount)), "money_goals_entry", onClick,
        { LevelBar(goal.progress, color = AreaTone.Green.color, height = 10.dp) })
}

private class Shortcut(val icon: ImageVector, val label: Int, val tone: AreaTone, val tag: String, val onClick: () -> Unit)

/** Icons with one word under them, four in a row: places to go, with no number to show. */
@Composable
private fun IconGrid(items: List<Shortcut>) {
    val colors = MaterialTheme.appColors
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
        items.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.s8), verticalAlignment = Alignment.Top) {
                row.forEach { item ->
                    Column(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = item.onClick)
                            .testTag(item.tag).defaultMinSize(minHeight = 48.dp).padding(vertical = Spacing.s8),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s8),
                    ) {
                        Box(Modifier.size(52.dp).clip(AppShapes.pill).background(colors.card), contentAlignment = Alignment.Center) {
                            Icon(item.icon, contentDescription = null, tint = item.tone.color, modifier = Modifier.size(24.dp))
                        }
                        Text(stringResource(item.label), style = AppType.caption, color = colors.textPrimary, textAlign = TextAlign.Center)
                    }
                }
                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
