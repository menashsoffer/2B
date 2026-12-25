package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Schedule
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
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.SplitBar
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.FundRow
import com.menash.myself.feature.money.PensionUi
import com.menash.myself.feature.money.domain.FundKind
import com.menash.myself.feature.money.domain.PensionFund
import com.menash.myself.feature.money.domain.PensionSnapshot
import java.time.format.DateTimeFormatter

data class PensionActions(
    val onAdd: () -> Unit = {},
    val onFund: (PensionFund) -> Unit = {},
    val onClose: () -> Unit = {},
)

private val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.yyyy")

@Composable
internal fun fundKindLabel(kind: FundKind): String = stringResource(
    when (kind) {
        FundKind.PENSION -> R.string.pension_kind_pension
        FundKind.HISHTALMUT -> R.string.pension_kind_hishtalmut
        FundKind.GEMEL -> R.string.pension_kind_gemel
    }
)

/** "פנסיה וחיסכון" full screen: totals, then each fund with its fee in shekels and its flags. */
@Composable
fun PensionContent(ui: PensionUi, actions: PensionActions, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(FloatingNavBarDefaults.contentPadding())
            .padding(start = Spacing.s16, end = Spacing.s16, top = Spacing.s8)
            .testTag("pension_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MoneySubScreen(title = stringResource(R.string.pension_title), onBack = actions.onClose)
        val total = ui.view.total
        if (total == null) {
            MoneySurface(testTag = "pension_empty") {
                Column(
                    modifier = Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s8),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s8),
                ) {
                    Text(stringResource(R.string.pension_empty_title), style = AppType.title, color = MaterialTheme.appColors.textPrimary)
                    Text(stringResource(R.string.pension_empty_detail), style = AppType.body, color = MaterialTheme.appColors.textSecondary)
                }
            }
            PrimaryButton(
                text = stringResource(R.string.pension_add),
                onClick = actions.onAdd,
                icon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth().testTag("pension_add_first"),
            )
        } else {
            Totals(total)
            GroupTitle(
                stringResource(R.string.pension_funds), actionIcon = Icons.Outlined.Add, actionLabel = stringResource(R.string.pension_add),
                actionTag = "pension_add", onAction = actions.onAdd,
            )
            MoneySurface(testTag = "pension_funds") {
                ui.view.rows.forEach { FundItem(it, actions) }
            }
        }
    }
}

/** What is saved, how much of it was put in and how much it earned, and what keeping it costs. */
@Composable
private fun Totals(total: PensionSnapshot) {
    val loss = total.profit.isNegative()
    DataCard(Modifier.testTag("pension_totals")) {
        Quiet(stringResource(R.string.pension_total_value))
        MoneyFigure(total.value)
        if (!loss) SplitBar(listOf(total.deposits.agorot to AreaTone.Blue.low, total.profit.agorot to AreaTone.Blue.color))
        Column {
            DotRow(stringResource(R.string.pension_total_deposits), formatMoney(total.deposits), AreaTone.Blue.low)
            DotRow(
                stringResource(R.string.pension_total_profit), formatMoney(total.profit), if (loss) MaterialTheme.appColors.danger else AreaTone.Blue.color,
                detail = stringResource(R.string.pension_total_profit_detail), danger = loss,
            )
            DotRow(
                stringResource(R.string.pension_total_fee), formatMoney(total.yearlyFee), AreaTone.Amber.color,
                detail = stringResource(R.string.pension_total_fee_detail), testTag = "pension_total_fee",
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FundItem(row: FundRow, actions: PensionActions) {
    val fund = row.fund
    val snapshot = row.snapshot
    AmountRow(
        title = "${fundKindLabel(fund.kind)} · ${fund.provider}",
        detail = listOf(
            stringResource(R.string.pension_fund_detail, formatMoney(snapshot.profit), formatMoney(snapshot.yearlyFee)),
            stringResource(R.string.pension_fund_updated, fund.lastUpdated.format(dateFormat)),
        ).joinToString(" · "),
        amount = formatMoney(fund.value),
        action = RowAction.Edit { actions.onFund(fund) },
        testTag = "pension_fund_${fund.id}",
    )
    val liquidOn = snapshot.liquidOn
    if (!row.priciest && !row.stale && liquidOn == null) return
    FlowRow(
        modifier = Modifier.padding(horizontal = Spacing.s16).padding(bottom = Spacing.s8),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s8),
        verticalArrangement = Arrangement.spacedBy(Spacing.s8),
    ) {
        if (row.priciest) {
            Chip(text = stringResource(R.string.pension_priciest), variant = ChipVariant.Warning, modifier = Modifier.testTag("pension_priciest"))
        }
        if (row.stale) {
            Chip(
                text = stringResource(R.string.pension_stale),
                variant = ChipVariant.Warning,
                leadingIcon = Icons.Outlined.Schedule,
                modifier = Modifier.testTag("pension_stale_${fund.id}"),
            )
        }
        if (liquidOn != null) {
            Chip(
                text = if (row.liquid) stringResource(R.string.pension_liquid) else stringResource(R.string.pension_liquid_on, liquidOn.format(dateFormat)),
                variant = if (row.liquid) ChipVariant.Success else ChipVariant.Default,
            )
        }
    }
}
