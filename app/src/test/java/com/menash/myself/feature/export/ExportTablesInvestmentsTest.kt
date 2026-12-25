package com.menash.myself.feature.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.export.ExportCell
import com.menash.myself.feature.export.ExportTablesTestHelper.empty
import com.menash.myself.feature.export.ExportTablesTestHelper.filled
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.domain.AccountEvent
import com.menash.myself.feature.money.domain.AccountEventKind
import com.menash.myself.feature.money.domain.CashFlow
import com.menash.myself.feature.money.domain.ChomeshPayment
import com.menash.myself.feature.money.domain.InvestmentData
import com.menash.myself.feature.money.domain.Trade
import com.menash.myself.feature.money.domain.TradeKind
import com.menash.myself.feature.money.domain.Usd
import com.menash.myself.feature.money.domain.afterTaxIls
import com.menash.myself.feature.money.domain.netProfit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class ExportTablesInvestmentsTest {

    @Test
    fun tradesSheet_oneRowPerTrade_newestBuyDateFirst() {
        val sheet = exportSheets(invested()).single { it.name == "עסקאות" }
        assertEquals(
            listOf(
                "סימול", "סוג", "תאריך קנייה", "כמות", "עלות בדולרים", "עמלת קנייה בדולרים",
                "תאריך מכירה", "תמורה בדולרים", "עמלת מכירה בדולרים", "מס בשקלים", "שער דולר במכירה",
                "רווח נטו בדולרים", "רווח אחרי מס בשקלים", "סטופ לוס", "סיבה",
            ),
            sheet.header,
        )
        assertEquals(2, sheet.rows.size)
        val sold = soldTrade()
        assertEquals(ExportCell.Text("STK1"), sheet.rows[0][0])
        assertEquals(ExportCell.Text("מסחר"), sheet.rows[0][1])
        assertEquals(ExportCell.Date(LocalDate.of(2026, 3, 4)), sheet.rows[0][2])
        assertEquals(ExportCell.Number(BigDecimal("12.5")), sheet.rows[0][3])
        assertEquals(ExportCell.Number(sold.buyCost.dollars), sheet.rows[0][4])
        assertEquals(ExportCell.Number(sold.buyFees.dollars), sheet.rows[0][5])
        assertEquals(ExportCell.Date(LocalDate.of(2026, 3, 20)), sheet.rows[0][6])
        assertEquals(ExportCell.Number(sold.sale!!.proceeds.dollars), sheet.rows[0][7])
        assertEquals(ExportCell.Number(sold.sale!!.fees.dollars), sheet.rows[0][8])
        assertEquals(ExportCell.Amount(sold.sale!!.taxIls), sheet.rows[0][9])
        assertEquals(ExportCell.Number(sold.sale!!.usdIlsAtSale), sheet.rows[0][10])
        assertEquals(ExportCell.Number(sold.netProfit()!!.dollars), sheet.rows[0][11])
        assertEquals(ExportCell.Amount(sold.afterTaxIls()!!), sheet.rows[0][12])
        assertEquals(ExportCell.Text("ETF1"), sheet.rows[1][0])
        assertEquals(ExportCell.Text("לטווח ארוך"), sheet.rows[1][1])
        val names = exportSheets(filled().copy(money = filled().money.copy(investments = portfolio()))).map { it.name }
        assertEquals(names.indexOf("חסכונות ונכסים") + 1, names.indexOf("עסקאות"))
    }

    @Test
    fun openTrade_leavesSaleAndProfitCellsEmpty() {
        val sheet = exportSheets(invested()).single { it.name == "עסקאות" }
        val open = sheet.rows.single { (it[0] as ExportCell.Text).value == "ETF1" }
        assertNull(open[6])
        assertNull(open[7])
        assertNull(open[8])
        assertNull(open[9])
        assertNull(open[10])
        assertNull(open[11])
        assertNull(open[12])
        assertEquals(ExportCell.Number(BigDecimal("35.5")), open[13])
        assertEquals(ExportCell.Text("תעודת סל של דנה"), open[14])
    }

    @Test
    fun cashFlowsSheet_oneRowPerFlow_newestFirst() {
        val sheet = exportSheets(invested()).single { it.name == "הפקדות ומשיכות" }
        assertEquals(listOf("תאריך", "סכום בשקלים", "סכום בדולרים"), sheet.header)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 6, 1)), sheet.rows[0][0])
        assertEquals(ExportCell.Amount(Money(-3_000_00)), sheet.rows[0][1])
        assertEquals(ExportCell.Number(Usd(-85_000).dollars), sheet.rows[0][2])
        assertEquals(ExportCell.Date(LocalDate.of(2026, 1, 15)), sheet.rows[1][0])
        assertEquals(ExportCell.Amount(Money(20_000_00)), sheet.rows[1][1])
    }

    @Test
    fun accountEventsSheet_oneRowPerEvent_newestFirst() {
        val sheet = exportSheets(invested()).single { it.name == "תנועות בחשבון ההשקעות" }
        assertEquals(listOf("תאריך", "סוג", "סכום בשקלים", "סימול"), sheet.header)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 5, 1)), sheet.rows[0][0])
        assertEquals(ExportCell.Text("דמי מנוי"), sheet.rows[0][1])
        assertEquals(ExportCell.Amount(Money(-2_500)), sheet.rows[0][2])
        assertNull(sheet.rows[0][3])
        assertEquals(ExportCell.Text("דיבידנד"), sheet.rows[1][1])
        assertEquals(ExportCell.Text("ETF1"), sheet.rows[1][3])
    }

    @Test
    fun chomeshPaymentsSheet_oneRowPerPayment_newestFirst() {
        val sheet = exportSheets(invested()).single { it.name == "תשלומי חומש" }
        assertEquals(listOf("תאריך", "סכום"), sheet.header)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 7, 1)), sheet.rows[0][0])
        assertEquals(ExportCell.Amount(Money(150_00)), sheet.rows[0][1])
        val names = exportSheets(invested()).map { it.name }
        assertEquals(
            listOf("עסקאות", "הפקדות ומשיכות", "תנועות בחשבון ההשקעות", "תשלומי חומש"),
            names,
        )
    }

    private fun invested() = empty().copy(money = MoneyData(investments = portfolio()))

    private fun portfolio() = InvestmentData(
        trades = listOf(openTrade(), soldTrade()),
        flows = listOf(
            CashFlow("flow-in", LocalDate.of(2026, 1, 15), Money(20_000_00), Usd(550_000)),
            CashFlow("flow-out", LocalDate.of(2026, 6, 1), Money(-3_000_00), Usd(-85_000)),
        ),
        events = listOf(
            AccountEvent("event-dividend", LocalDate.of(2026, 4, 30), AccountEventKind.DIVIDEND, Money(4_250), "ETF1"),
            AccountEvent("event-fee", LocalDate.of(2026, 5, 1), AccountEventKind.SUBSCRIPTION_FEE, Money(-2_500)),
        ),
        payments = listOf(ChomeshPayment("chomesh-1", LocalDate.of(2026, 7, 1), Money(150_00))),
    )

    private fun openTrade() = Trade(
        "trade-open", "ETF1", TradeKind.LONG_TERM, LocalDate.of(2026, 2, 3), Usd(400_000), BigDecimal("10"),
        buyFees = Usd(1_000), reason = "תעודת סל של דנה", stopLoss = BigDecimal("35.5"),
    )

    private fun soldTrade() = Trade(
        "trade-sold", "STK1", TradeKind.TRADING, LocalDate.of(2026, 3, 4), Usd(250_000), BigDecimal("12.5"),
        sale = Trade.Sale(LocalDate.of(2026, 3, 20), Usd(275_000), Usd(800), Money(60_00), BigDecimal("3.61")),
    )
}
