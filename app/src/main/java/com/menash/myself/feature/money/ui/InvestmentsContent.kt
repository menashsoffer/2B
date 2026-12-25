package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.LiquidVessel
import com.menash.myself.core.designsystem.component.MoneyFormatter
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.InvestmentsView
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

@Composable
private fun signColor(money: Money): Color? = when {
    money.isNegative() -> MaterialTheme.appColors.danger
    money.isPositive() -> MaterialTheme.appColors.success
    else -> null
}

/** "תיק השקעות": value in shekels and dollars, what the dollar did, chomesh, open holdings, trading record, benchmarks. */
@Composable
fun InvestmentsContent(view: InvestmentsView?, onClose: () -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = Spacing.s16)
            .testTag("investments_content"),
        contentPadding = FloatingNavBarDefaults.contentPadding(),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        item("header") {
            MoneySubScreen(title = stringResource(R.string.invest_title), subtitle = stringResource(R.string.invest_subtitle), onBack = onClose)
        }
        if (view == null) {
            item("empty") { Text(stringResource(R.string.invest_empty), style = AppType.body, color = MaterialTheme.appColors.textSecondary) }
            return@LazyColumn
        }
        view.returns?.let { r -> item("value") { Value(view, r) } }
        item("chomesh") { Chomesh(view) }
        view.open?.takeIf { it.positions.isNotEmpty() }?.let { open ->
            item("open") {
                SectionTitle(stringResource(R.string.invest_open))
                MoneySurface(modifier = Modifier.padding(top = Spacing.s8), testTag = "investments_open") {
                    open.positions.forEach { p ->
                        AmountRow(
                            title = p.trade.symbol,
                            detail = stringResource(R.string.invest_open_detail, ratioText(p.weight).orEmpty(), ratioText(p.profitPercent).orEmpty()),
                            amount = usdText(p.value),
                            testTag = "investments_open_${p.trade.id}",
                        )
                    }
                    if (open.missingPrices.isNotEmpty()) {
                        AmountRow(title = stringResource(R.string.invest_missing_prices, open.missingPrices.joinToString(", ")), amount = null)
                    }
                }
            }
        }
        item("record") { Record(view) }
        if (view.benchmarks.isNotEmpty() && view.returns != null) item("benchmarks") { Benchmarks(view, view.returns) }
    }
}

@Composable
private fun Value(view: InvestmentsView, r: PortfolioReturn) {
    val date = view.asOf?.format(investDate).orEmpty()
    LiquidVessel(
        level = 0.6f,
        label = stringResource(R.string.invest_as_of, date),
        value = MoneyFormatter.format(r.valueIls),
        detail = stringResource(R.string.invest_value_usd, usdText(r.valueUsd)),
        splashKey = r.valueIls,
        modifier = Modifier.testTag("investments_vessel"),
    )
    MoneySurface(modifier = Modifier.padding(top = Spacing.s16), testTag = "investments_returns") {
        AmountRow(title = stringResource(R.string.invest_deposited), amount = formatMoney(r.depositedIls), detail = usdText(r.depositedUsd))
        AmountRow(
            title = stringResource(R.string.invest_profit_ils), amount = formatMoney(r.profitIls),
            detail = ratioText(r.percentIls), amountColor = signColor(r.profitIls), testTag = "investments_profit_ils",
        )
        AmountRow(
            title = stringResource(R.string.invest_profit_usd), amount = usdText(r.profitUsd),
            detail = ratioText(r.percentUsd), testTag = "investments_profit_usd",
        )
        AmountRow(
            title = stringResource(R.string.invest_currency), amount = formatMoney(r.currencyEffect),
            detail = stringResource(R.string.invest_currency_detail), amountColor = signColor(r.currencyEffect), testTag = "investments_currency",
        )
        view.taxIfSold?.let { AmountRow(title = stringResource(R.string.invest_tax_if_sold), amount = formatMoney(it)) }
    }
}

@Composable
private fun Chomesh(view: InvestmentsView) {
    val c = view.chomesh
    SectionTitle(stringResource(R.string.invest_chomesh))
    MoneySurface(modifier = Modifier.padding(top = Spacing.s8), testTag = "investments_chomesh") {
        AmountRow(
            title = if (c.balance.isNegative()) stringResource(R.string.invest_chomesh_credit) else stringResource(R.string.invest_chomesh_owed),
            amount = MoneyFormatter.format(Money(kotlin.math.abs(c.balance.agorot)), includeAgorot = true),
            detail = stringResource(R.string.invest_chomesh_detail),
            amountColor = if (c.balance.isPositive()) MaterialTheme.appColors.danger else MaterialTheme.appColors.success,
            testTag = "investments_chomesh_balance",
        )
        AmountRow(title = stringResource(R.string.invest_chomesh_trades), amount = MoneyFormatter.format(c.fromTrades, includeAgorot = true))
        AmountRow(title = stringResource(R.string.invest_chomesh_credits), amount = MoneyFormatter.format(c.fromTaxCredits, includeAgorot = true))
        AmountRow(title = stringResource(R.string.invest_chomesh_dividends), amount = MoneyFormatter.format(c.fromDividends, includeAgorot = true))
        AmountRow(title = stringResource(R.string.invest_chomesh_paid), amount = MoneyFormatter.format(c.paid, includeAgorot = true))
    }
}

@Composable
private fun Record(view: InvestmentsView) {
    val s = view.stats
    SectionTitle(stringResource(R.string.invest_record))
    MoneySurface(modifier = Modifier.padding(top = Spacing.s8), testTag = "investments_record") {
        AmountRow(
            title = stringResource(R.string.invest_record_trades, view.closedTrades),
            detail = stringResource(R.string.invest_record_split, s.wins, s.losses),
            amount = usdText(s.totalNet),
        )
        AmountRow(title = stringResource(R.string.invest_record_avg_win), amount = usdText(s.averageWin))
        AmountRow(title = stringResource(R.string.invest_record_avg_loss), amount = usdText(s.averageLoss))
        s.profitFactor?.let { AmountRow(title = stringResource(R.string.invest_record_pf), amount = it.setScale(2, RoundingMode.HALF_UP).toPlainString()) }
        AmountRow(title = stringResource(R.string.invest_record_fees), amount = usdText(s.buyFees + s.sellFees))
        AmountRow(title = stringResource(R.string.invest_record_tax), amount = formatMoney(s.taxIls))
    }
}

@Composable
private fun Benchmarks(view: InvestmentsView, mine: PortfolioReturn) {
    SectionTitle(stringResource(R.string.invest_benchmarks))
    MoneySurface(modifier = Modifier.padding(top = Spacing.s8), testTag = "investments_benchmarks") {
        AmountRow(
            title = stringResource(R.string.invest_benchmark_mine),
            detail = stringResource(R.string.invest_benchmark_detail, ratioText(mine.percentIls).orEmpty()),
            amount = formatMoney(mine.profitIls), amountColor = signColor(mine.profitIls),
        )
        view.benchmarks.forEach { b ->
            AmountRow(
                title = b.symbol,
                detail = stringResource(R.string.invest_benchmark_detail, ratioText(b.result.percentIls).orEmpty()),
                amount = formatMoney(b.result.profitIls), amountColor = signColor(b.result.profitIls),
                testTag = "investments_benchmark_${b.symbol}",
            )
        }
        Text(stringResource(R.string.invest_benchmark_note), style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
    }
}
