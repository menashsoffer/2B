package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.BigFigure
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.LevelBar
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.MoneyFormatter
import com.menash.myself.core.designsystem.component.RankedBar
import com.menash.myself.core.designsystem.component.SplitBar
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.InvestmentsView
import com.menash.myself.feature.money.domain.OpenPortfolio
import com.menash.myself.feature.money.domain.PortfolioReturn
import com.menash.myself.feature.money.domain.Usd
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

private val investDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.yyyy")

internal fun usdText(usd: Usd): String {
    val fmt = NumberFormat.getNumberInstance(Locale.US).apply { minimumFractionDigits = 0; maximumFractionDigits = 0 }
    val abs = fmt.format(usd.dollars.abs())
    return if (usd.cents < 0) "-$$abs" else "$$abs"
}

internal fun ratioText(ratio: BigDecimal?): String? =
    ratio?.movePointRight(2)?.setScale(1, RoundingMode.HALF_UP)?.toPlainString()?.let { "$it%" }

private fun size(money: Money): Money = if (money.isNegative()) Money.ZERO - money else money

@Composable
private fun signColor(negative: Boolean): Color = if (negative) MaterialTheme.appColors.danger else MaterialTheme.appColors.success

/** "תיק השקעות": what it is worth, where the profit came from, the holdings, chomesh, closed trades and benchmarks. */
@Composable
fun InvestmentsContent(view: InvestmentsView?, onClose: () -> Unit, modifier: Modifier = Modifier) {
    MoneyBack(onClose)
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("investments_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("header") { MoneySubScreen(title = stringResource(R.string.invest_title), onBack = onClose) }
        if (view == null) {
            item("empty") { Text(stringResource(R.string.invest_empty), style = AppType.body, color = MaterialTheme.appColors.textSecondary) }
            return@LazyColumn
        }
        view.returns?.let { r ->
            item("value") { Value(view, r) }
            item("why") { WhyThisProfit(view, r) }
        }
        view.open?.takeIf { it.positions.isNotEmpty() }?.let { open -> item("open") { Holdings(open) } }
        item("chomesh") { Chomesh(view) }
        item("record") { Record(view) }
        if (view.benchmarks.isNotEmpty() && view.returns != null) item("benchmarks") { Benchmarks(view, view.returns) }
    }
}

@Composable
private fun Value(view: InvestmentsView, r: PortfolioReturn) {
    val loss = r.profitIls.isNegative()
    DataCard(Modifier.testTag("investments_vessel")) {
        Quiet(stringResource(R.string.invest_as_of, view.asOf?.format(investDate).orEmpty()))
        MoneyFigure(r.valueIls)
        Quiet(stringResource(R.string.invest_value_usd, usdText(r.valueUsd)))
        // A split of the whole is true only while there is a profit; a loss is a level under what was deposited.
        if (loss) LevelBar((r.valueIls.agorot.toDouble() / r.depositedIls.agorot.coerceAtLeast(1)).toFloat(), color = AreaTone.Violet.color)
        else SplitBar(listOf(r.depositedIls.agorot to AreaTone.Violet.low, r.profitIls.agorot to AreaTone.Violet.color))
        Column(Modifier.testTag("investments_returns")) {
            DotRow(stringResource(R.string.invest_deposited), formatMoney(r.depositedIls), AreaTone.Violet.low)
            DotRow(
                stringResource(if (loss) R.string.invest_loss_ils else R.string.invest_profit_ils), formatMoney(size(r.profitIls)),
                if (loss) MaterialTheme.appColors.danger else AreaTone.Violet.color, detail = ratioText(r.percentIls?.abs()), testTag = "investments_profit_ils",
            )
        }
    }
}

/** The shekel profit is the investments' own profit and what the dollar did to the money meanwhile. */
@Composable
private fun WhyThisProfit(view: InvestmentsView, r: PortfolioReturn) {
    val parts = listOf(R.string.invest_from_investing to r.fromInvesting, R.string.invest_currency to r.currencyEffect)
    val most = parts.maxOf { size(it.second).agorot }.coerceAtLeast(1L).toFloat()
    GroupTitle(stringResource(R.string.invest_why))
    DataCard(Modifier.testTag("investments_currency")) {
        parts.forEach { (name, amount) ->
            RankedBar(
                stringResource(name), signed(amount), size(amount).agorot / most, color = signColor(amount.isNegative()),
                note = if (name == R.string.invest_currency) stringResource(R.string.invest_currency_detail)
                else stringResource(R.string.invest_profit_usd, usdText(r.profitUsd), ratioText(r.percentUsd).orEmpty()),
            )
        }
        view.taxIfSold?.let { Quiet(stringResource(R.string.invest_tax_if_sold, formatMoney(it))) }
    }
}

/** Plus and minus are said, not only coloured. */
private fun signed(money: Money): String = if (money.isPositive()) "+" + formatMoney(money) else formatMoney(money)

@Composable
private fun Holdings(open: OpenPortfolio) {
    val positions = open.positions.sortedByDescending { it.value.cents }
    val most = positions.first().value.cents.coerceAtLeast(1).toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        GroupTitle(stringResource(R.string.invest_open))
        DataCard(Modifier.testTag("investments_open")) {
            positions.forEach { p ->
                val down = p.profitPercent.signum() < 0
                RankedBar(
                    p.trade.symbol, usdText(p.value), p.value.cents / most, Modifier.testTag("investments_open_${p.trade.id}"), color = AreaTone.Violet.color,
                    note = stringResource(if (down) R.string.invest_open_down else R.string.invest_open_up, ratioText(p.profitPercent.abs()).orEmpty(), ratioText(p.weight).orEmpty()),
                    noteColor = signColor(down),
                )
            }
            if (open.missingPrices.isNotEmpty()) Quiet(stringResource(R.string.invest_missing_prices, open.missingPrices.joinToString(", ")))
        }
    }
}

/** A figure and its sentence, with the calculation behind one tap. */
@Composable
private fun Explained(title: Int, tag: String, summary: @Composable () -> Unit, rows: @Composable () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        GroupTitle(stringResource(title))
        MoneySurface(testTag = tag) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = Spacing.s8)) { summary() }
            AmountRow(stringResource(R.string.invest_how), null, titleStyle = AppType.caption, action = RowAction.Expand(expanded) { expanded = !expanded }, testTag = "${tag}_how")
            if (expanded) rows()
        }
    }
}

@Composable
private fun Chomesh(view: InvestmentsView) {
    val c = view.chomesh
    Explained(R.string.invest_chomesh, "investments_chomesh", summary = {
        MoneyFigure(size(c.balance), Modifier.testTag("investments_chomesh_balance"), style = AppType.numberCompact, includeAgorot = true)
        Quiet(stringResource(if (c.balance.isNegative()) R.string.invest_chomesh_credit else R.string.invest_chomesh_owed))
    }) {
        listOf(
            R.string.invest_chomesh_trades to c.fromTrades, R.string.invest_chomesh_credits to c.fromTaxCredits,
            R.string.invest_chomesh_dividends to c.fromDividends, R.string.invest_chomesh_paid to c.paid,
        ).forEach { (name, amount) -> AmountRow(title = stringResource(name), amount = MoneyFormatter.format(amount, includeAgorot = true)) }
        Quiet(stringResource(R.string.invest_chomesh_detail), Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s4))
    }
}

@Composable
private fun Record(view: InvestmentsView) {
    val s = view.stats
    Explained(R.string.invest_record, "investments_record", summary = {
        BigFigure(s.totalNet.cents, { usdText(Usd(it)) }, style = AppType.numberCompact)
        Quiet(stringResource(R.string.invest_record_trades, view.closedTrades))
        SplitBar(listOf(s.wins.toLong() to MaterialTheme.appColors.success, s.losses.toLong() to MaterialTheme.appColors.danger), Modifier.padding(vertical = Spacing.s8), height = 10.dp)
        Quiet(stringResource(R.string.invest_record_split, s.wins, s.losses))
    }) {
        AmountRow(title = stringResource(R.string.invest_record_avg_win), amount = usdText(s.averageWin))
        AmountRow(title = stringResource(R.string.invest_record_avg_loss), amount = usdText(s.averageLoss))
        s.profitFactor?.let { AmountRow(title = stringResource(R.string.invest_record_pf), amount = it.setScale(2, RoundingMode.HALF_UP).toPlainString()) }
        AmountRow(title = stringResource(R.string.invest_record_fees), amount = usdText(s.buyFees + s.sellFees))
        AmountRow(title = stringResource(R.string.invest_record_tax), amount = formatMoney(s.taxIls))
    }
}

/** The same deposits, had they gone into an index. The portfolio is in full colour, the indexes are not. */
@Composable
private fun Benchmarks(view: InvestmentsView, mine: PortfolioReturn) {
    val rows = listOf(stringResource(R.string.invest_benchmark_mine) to mine) + view.benchmarks.map { it.symbol to it.result }
    val most = rows.maxOf { size(it.second.profitIls).agorot }.coerceAtLeast(1L).toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        GroupTitle(stringResource(R.string.invest_benchmarks))
        DataCard(Modifier.testTag("investments_benchmarks")) {
            rows.forEachIndexed { index, (name, result) ->
                RankedBar(
                    name, signed(result.profitIls), size(result.profitIls).agorot / most, color = if (index == 0) AreaTone.Violet.color else AreaTone.Violet.low,
                    note = stringResource(R.string.invest_benchmark_detail, ratioText(result.percentIls).orEmpty()),
                    noteColor = if (result.profitIls.isNegative()) MaterialTheme.appColors.danger else null,
                )
            }
            Quiet(stringResource(R.string.invest_benchmark_note))
        }
    }
}
