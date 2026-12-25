package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.quietCurrency
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.designsystem.theme.tabular
import com.menash.myself.feature.money.BigPicture
import com.menash.myself.feature.money.EditKind
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.domain.AssetKind
import java.text.DecimalFormat
import java.time.format.DateTimeFormatter

private val updatedFormat = DateTimeFormatter.ofPattern("d.M.yyyy")

/** What was typed in by hand: safety cushion, assets, debts and savings. A group with nothing in it is not shown. */
@Composable
internal fun HubDetails(picture: BigPicture, actions: MoneyActions) {
    Cushion(picture, actions)
    val colors = MaterialTheme.appColors
    if (picture.assets.isNotEmpty()) {
        AddTitle(R.string.money_assets, EditKind.ASSET, actions)
        MoneySurface(testTag = "money_assets") {
            picture.assets.forEach { row ->
                val asset = row.asset
                val liability = asset.kind == AssetKind.LIABILITY
                AmountRow(
                    title = asset.name,
                    detail = listOfNotNull(
                        stringResource(R.string.money_liability).takeIf { liability },
                        stringResource(if (row.stale) R.string.money_stale else R.string.money_asset_updated, asset.lastUpdated.format(updatedFormat)),
                    ).joinToString(" · "),
                    amount = formatMoney(asset.balance),
                    amountColor = if (liability) colors.danger else null,
                    detailColor = if (row.stale) colors.warning else null,
                    action = RowAction.Edit { actions.onEdit(MoneyEntry.AssetEntry(asset)) },
                    testTag = "money_asset_${asset.id}",
                )
            }
        }
    }
    if (picture.debts.isNotEmpty()) {
        AddTitle(R.string.money_debts, EditKind.DEBT, actions)
        MoneySurface(testTag = "money_debts") {
            picture.debts.forEach { entry ->
                val debt = entry.value
                AmountRow(
                    title = debt.creditor,
                    detail = stringResource(R.string.hub_debt_detail, formatMoney(debt.monthlyPayment), debt.remainingPayments),
                    amount = formatMoney(debt.balance),
                    action = RowAction.Edit { actions.onEdit(entry) },
                    testTag = "money_debt_${debt.id}",
                )
            }
        }
    }
    if (picture.savings.isNotEmpty()) {
        AddTitle(R.string.money_savings, EditKind.SAVING, actions)
        MoneySurface(testTag = "money_savings") {
            picture.savings.forEach { entry ->
                val saving = entry.value
                AmountRow(
                    title = saving.name,
                    detail = listOfNotNull(
                        stringResource(R.string.hub_saving_detail, formatMoney(saving.monthlyDeposit)),
                        saving.maturity?.let { stringResource(R.string.money_saving_maturity, hebrewMonthYear(it)) },
                    ).joinToString(" · "),
                    amount = formatMoney(saving.accumulated),
                    action = RowAction.Edit { actions.onEdit(entry) },
                    testTag = "money_saving_${saving.id}",
                )
            }
        }
    }
}

@Composable
private fun AddTitle(title: Int, kind: EditKind, actions: MoneyActions) = GroupTitle(
    stringResource(title), actionIcon = Icons.Outlined.Add, actionLabel = stringResource(R.string.money_add),
    actionTag = "money_add_${kind.name.lowercase()}", onAction = { actions.onAddKind(kind) },
)

/** Two averages side by side, and the months they are taken from. Hidden until one of them exists. */
@Composable
private fun Cushion(picture: BigPicture, actions: MoneyActions) {
    val cushion = picture.cushionMonths
    val saving = picture.monthlySaving
    if (cushion == null && saving == null) return
    GroupTitle(stringResource(R.string.money_cushion))
    DataCard(Modifier.testTag("money_cushion")) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s16)) {
            if (cushion != null) Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                Text(stringResource(R.string.money_cushion_value, DecimalFormat("0.#").format(cushion)), style = AppType.numberCompact, color = MaterialTheme.appColors.textPrimary)
                Quiet(if (picture.cushionFromClosed) stringResource(R.string.hub_cushion_note) else stringResource(R.string.money_cushion_basis))
            }
            if (saving != null) Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}.testTag("money_saving_rate")) {
                MoneyFigure(saving, style = AppType.numberCompact)
                Quiet(stringResource(R.string.money_saving_rate))
            }
        }
        picture.averagesCurrentMonth?.let { AveragesWindowPicker(picture.averagesFrom, it, actions.onAveragesFrom) }
    }
}

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier) =
    Text(text, style = AppType.caption, color = MaterialTheme.appColors.textSecondary, modifier = modifier)

/** One part of a split inside its card: its colour, its name and its amount. */
@Composable
internal fun DotRow(
    name: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
    danger: Boolean = false,
    testTag: String = "dot_row",
) {
    val colors = MaterialTheme.appColors
    Row(
        modifier = modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick).defaultMinSize(minHeight = 48.dp) else Modifier.defaultMinSize(minHeight = 40.dp))
            .semantics(mergeDescendants = true) {}.testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(10.dp).clip(AppShapes.pill).background(color))
        Column(Modifier.weight(1f)) {
            Text(name, style = AppType.body, color = colors.textPrimary)
            if (detail != null) Quiet(detail)
        }
        Text(quietCurrency(value, colors.textSecondary), style = AppType.body.tabular(), color = if (danger) colors.danger else colors.textPrimary)
    }
}
