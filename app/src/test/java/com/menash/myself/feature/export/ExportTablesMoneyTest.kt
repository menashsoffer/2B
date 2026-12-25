package com.menash.myself.feature.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.export.ExportCell
import com.menash.myself.feature.export.ExportTablesTestHelper.charges
import com.menash.myself.feature.export.ExportTablesTestHelper.filled
import com.menash.myself.feature.export.ExportTablesTestHelper.line
import com.menash.myself.feature.export.ExportTablesTestHelper.month
import com.menash.myself.feature.export.ExportTablesTestHelper.periodic
import com.menash.myself.feature.money.domain.AmountChange
import com.menash.myself.feature.money.domain.AmountHistory
import com.menash.myself.feature.money.domain.amountFor
import com.menash.myself.feature.money.domain.chargeYears
import com.menash.myself.feature.money.domain.monthlyReserve
import com.menash.myself.feature.money.importer.Source
import com.menash.myself.feature.money.importer.monthLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class ExportTablesMoneyTest {

    @Test
    fun transactionsSheet_oneRowPerStoredLine() {
        val sheets = exportSheets(filled())
        val sheet = sheets.single { it.name == "תנועות" }
        assertEquals(listOf("תאריך", "חודש חיוב", "שם", "סכום", "קטגוריה", "מקור", "מצב"), sheet.header)
        assertEquals(3, sheet.rows.size)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 20)), sheet.rows[0][0])
        assertEquals(ExportCell.Text("2026-12"), sheet.rows[0][1])
        assertEquals(ExportCell.Text("מכולת של דנה"), sheet.rows[0][2])
        assertEquals(ExportCell.Amount(Money(12_50)), sheet.rows[0][3])
        assertEquals(ExportCell.Text("מזון"), sheet.rows[0][4])
        assertEquals(ExportCell.Text("מקס"), sheet.rows[0][5])
    }

    @Test
    fun planSheet_oneRowPerPlanItem() {
        val sheet = exportSheets(filled()).single { it.name == "תכנון" }
        assertEquals(listOf("סוג", "שם", "סכום", "מטבע", "תדירות", "קטגוריה", "כרטיס"), sheet.header)
        assertEquals(listOf("הכנסה", "הוצאה קבועה", "מנוי", "תקציב שוטף", "תקציב תקופתי"), sheet.rows.map { (it[0] as ExportCell.Text).value })
        assertEquals(ExportCell.Text("משכורת של דנה"), sheet.rows[0][1])
        assertEquals(ExportCell.Text("USD"), sheet.rows[2][3])
        assertEquals(ExportCell.Number(BigDecimal("20.00")), sheet.rows[2][2])
        assertEquals(ExportCell.Text("כל חודש"), sheet.rows[2][4])
        assertEquals(ExportCell.Text("ויזה דמו"), sheet.rows[2][6])
        assertEquals(ExportCell.Amount(monthlyReserve(periodic())), sheet.rows[4][2])
    }

    @Test
    fun installmentsSheet_oneRowPerPurchase() {
        val sheet = exportSheets(filled()).single { it.name == "תשלומים" }
        assertEquals(listOf("שם", "סכום כולל", "מספר תשלומים", "חודש ראשון", "כרטיס"), sheet.header)
        assertEquals(1, sheet.rows.size)
        assertEquals(ExportCell.Text("מקרר של דנה"), sheet.rows[0][0])
        assertEquals(ExportCell.Amount(Money(60_000)), sheet.rows[0][1])
        assertEquals(ExportCell.Number(BigDecimal(6)), sheet.rows[0][2])
        assertEquals(ExportCell.Text("2026-11"), sheet.rows[0][3])
        assertEquals(ExportCell.Text("ויזה דמו"), sheet.rows[0][4])
    }

    @Test
    fun debtsSheet_oneRowPerDebt() {
        val sheet = exportSheets(filled()).single { it.name == "חובות" }
        assertEquals(listOf("נושה", "יתרה", "נכון לתאריך", "ריבית שנתית באחוזים", "תשלומים שנותרו", "תשלום חודשי"), sheet.header)
        assertEquals(ExportCell.Text("קופת דמו"), sheet.rows[0][0])
        assertEquals(ExportCell.Amount(Money(24_000_00)), sheet.rows[0][1])
        assertEquals(ExportCell.Date(LocalDate.of(2026, 11, 30)), sheet.rows[0][2])
        assertEquals(ExportCell.Number(BigDecimal("3.5")), sheet.rows[0][3])
        assertEquals(ExportCell.Number(BigDecimal(12)), sheet.rows[0][4])
        assertEquals(ExportCell.Amount(Money(2_000_00)), sheet.rows[0][5])
    }

    @Test
    fun bankAccountsSheet_oneRowPerAccount_negativeBalanceKept() {
        val sheet = exportSheets(filled()).single { it.name == "חשבונות עו״ש" }
        assertEquals(listOf("שם", "יתרה", "נכון לתאריך", "מסגרת", "ריבית על המינוס באחוזים", "ריבית זכות באחוזים"), sheet.header)
        assertEquals(1, sheet.rows.size)
        assertEquals(6, sheet.rows[0].size)
        assertEquals(ExportCell.Text("עו״ש של דנה"), sheet.rows[0][0])
        assertEquals(ExportCell.Amount(Money(-1_250_00)), sheet.rows[0][1])
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 20)), sheet.rows[0][2])
        assertEquals(ExportCell.Amount(Money(5_000_00)), sheet.rows[0][3])
        assertEquals(ExportCell.Number(BigDecimal("8.5")), sheet.rows[0][4])
        assertEquals(ExportCell.Number(BigDecimal("0.1")), sheet.rows[0][5])
        val names = exportSheets(filled()).map { it.name }
        assertEquals(names.indexOf("חובות") + 1, names.indexOf("חשבונות עו״ש"))
    }

    @Test
    fun savingsSheet_savingAssetAndPension() {
        val sheet = exportSheets(filled()).single { it.name == "חסכונות ונכסים" }
        assertEquals(listOf("סוג", "שם", "יתרה", "הפקדה חודשית", "עודכן בתאריך"), sheet.header)
        assertEquals(listOf("חיסכון", "נכס", "פנסיה"), sheet.rows.map { (it[0] as ExportCell.Text).value })
        assertEquals(ExportCell.Text("חיסכון של דנה"), sheet.rows[0][1])
        assertEquals(ExportCell.Amount(Money(12_000_00)), sheet.rows[0][2])
        assertEquals(ExportCell.Amount(Money(500_00)), sheet.rows[0][3])
        assertNull(sheet.rows[0][4])
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 1)), sheet.rows[1][4])
        assertNull(sheet.rows[1][3])
        assertEquals(ExportCell.Text("קרן דמו"), sheet.rows[2][1])
    }

    @Test
    fun donationsSheet_oneRowPerDonation() {
        val sheet = exportSheets(filled()).single { it.name == "תרומות" }
        assertEquals(listOf("תאריך", "ארגון", "סכום", "הוגש להחזר מס"), sheet.header)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 10)), sheet.rows[0][0])
        assertEquals(ExportCell.Text("עמותת דמו"), sheet.rows[0][1])
        assertEquals(ExportCell.Amount(Money(180_00)), sheet.rows[0][2])
        assertEquals(ExportCell.Text("כן"), sheet.rows[0][3])
        assertEquals(ExportCell.Text("לא"), sheet.rows[1][3])
    }

    @Test
    fun closedMonthsSheet_oneRowPerClosedMonth() {
        val sheet = exportSheets(filled()).single { it.name == "חודשים סגורים" }
        assertEquals(listOf("חודש", "הכנסות", "הוצאות", "הפרש"), sheet.header)
        assertEquals(ExportCell.Text("2026-11"), sheet.rows[0][0])
        assertEquals(ExportCell.Amount(Money(10_000_00)), sheet.rows[0][1])
        assertEquals(ExportCell.Amount(Money(7_000_00)), sheet.rows[0][2])
        assertEquals(ExportCell.Amount(Money(3_000_00)), sheet.rows[0][3])
        assertEquals(ExportCell.Text("2026-10"), sheet.rows[1][0])
    }

    @Test
    fun chargesSheet_oneRowPerCharge() {
        val sheet = exportSheets(filled()).single { it.name == "טעינות רכב" }
        assertEquals(listOf("שנה", "תאריך", "חניון", "מחיר לקוט״ש", "קוט״ש", "חשמל", "חניה", "סך הכול"), sheet.header)
        val dated = charges()[0]
        assertEquals(ExportCell.Number(BigDecimal(2026)), sheet.rows[0][0])
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 4)), sheet.rows[0][1])
        assertEquals(ExportCell.Text("חניון דמו"), sheet.rows[0][2])
        assertEquals(ExportCell.Number(BigDecimal("1.05")), sheet.rows[0][3])
        assertEquals(ExportCell.Number(BigDecimal("40.125")), sheet.rows[0][4])
        assertEquals(ExportCell.Amount(dated.energy), sheet.rows[0][5])
        assertEquals(ExportCell.Amount(dated.parking), sheet.rows[0][6])
        assertEquals(ExportCell.Amount(dated.total), sheet.rows[0][7])
    }

    @Test
    fun rule3_planAmountIsTheAmountInForceThisMonth() {
        val input = filled()
        val income = input.money.items.incomes.single()
        val subscription = input.money.items.subscriptions.single()
        assertEquals(amountFor(income, month), Money(15_000_00))
        assertEquals(amountFor(subscription, month), Money(20_00))
        val plan = exportSheets(input).single { it.name == "תכנון" }
        assertEquals(ExportCell.Amount(amountFor(income, month)!!), plan.rows[0][2])
        assertEquals(ExportCell.Number(BigDecimal.valueOf(amountFor(subscription, month)!!.agorot, 2)), plan.rows[2][2])
        val later = income.copy(amounts = AmountHistory(listOf(AmountChange(YearMonth.of(2027, 1), Money(1)))))
        val future = input.copy(money = input.money.copy(items = input.money.items.copy(incomes = listOf(later))))
        assertNull(exportSheets(future).single { it.name == "תכנון" }.rows[0][2])
    }

    @Test
    fun rule4_transactionsUseDisplayNameCategorySignAndNoAccountNumber() {
        val salary = line(
            "inc-line", LocalDate.of(2026, 12, 5), "SALARY DEMO", Money(-100_00),
            Source.HAPOALIM, "hapoalim", categoryId = "inc-dana",
        )
        val input = filled().let { it.copy(transactions = it.transactions + salary) }
        val sheet = exportSheets(input).single { it.name == "תנועות" }
        val grocery = input.transactions.single { it.row.description == "GROCERY DEMO" }
        assertEquals(input.memory.displayName(grocery.row.description), (sheet.rows[0][2] as ExportCell.Text).value)
        val december = monthLines(input.transactions, month, input.memory, input.money.categories, setOf("inc-dana"))
        val screen = december.lines.single { it.id == grocery.id }
        assertEquals("current-1", screen.categoryId)
        assertEquals(ExportCell.Text("מזון"), sheet.rows[0][4])
        val chosen = input.transactions.single { it.categoryId == "current-1" && it.row.description == "CAFE DEMO" }
        val chosenLine = december.lines.single { it.id == chosen.id }
        assertEquals("current-1", chosenLine.categoryId)
        assertEquals(ExportCell.Amount(Money(4_00)), sheet.rows.single { (it[2] as ExportCell.Text).value == "CAFE DEMO" }[3])
        assertEquals(ExportCell.Amount(Money(-100_00)), sheet.rows.single { (it[2] as ExportCell.Text).value == "SALARY DEMO" }[3])
        val waiting = sheet.rows.single { (it[2] as ExportCell.Text).value == "FX DEMO" }
        assertNull(waiting[3])
        assertEquals(ExportCell.Text("מחכה לשער"), waiting[6])
        val dumped = sheet.rows.flatten().mapNotNull { (it as? ExportCell.Text)?.value }.joinToString()
        assertFalse(dumped.contains("max-0000"))
        assertFalse(dumped.contains("0000"))
        assertTrue(sheet.rows.all { (it[5] as ExportCell.Text).value in setOf("מקס", "כאל", "בנק הפועלים", "וואן זירו") })
        assertEquals(Money(12_50), grocery.row.charge)
    }

    @Test
    fun rule5_chargeTotalsFromEnergyAndTotal_undatedKeepsYear() {
        val sheet = exportSheets(filled()).single { it.name == "טעינות רכב" }
        val ordered = chargeYears(charges()).flatMap { it.charges }
        assertEquals(ordered.map { it.energy }, sheet.rows.map { (it[5] as ExportCell.Amount).value })
        assertEquals(ordered.map { it.total }, sheet.rows.map { (it[7] as ExportCell.Amount).value })
        val undated = sheet.rows.single { it[1] == null }
        assertEquals(ExportCell.Number(BigDecimal(2025)), undated[0])
        assertNull(undated[1])
    }

    @Test
    fun rule9_reusedPublicFunctionsDriveCategoryAndAmount() {
        val input = filled()
        val line = monthLines(input.transactions, month, input.memory, input.money.categories).lines
            .single { it.row.description == "GROCERY DEMO" }
        assertEquals("current-1", line.categoryId)
        assertEquals(amountFor(input.money.items.fixedExpenses.single(), month), Money(3_600_00))
        assertEquals(charges()[0].energy + charges()[0].parking, charges()[0].total)
    }
}
