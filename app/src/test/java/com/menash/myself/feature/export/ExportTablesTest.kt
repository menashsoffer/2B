package com.menash.myself.feature.export

import com.menash.myself.core.domain.model.Money
import com.menash.myself.core.export.ExportCell
import com.menash.myself.core.export.ExportSheet
import com.menash.myself.feature.hours.data.HoursData
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.learning.domain.Lesson
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.money.data.MoneyData
import com.menash.myself.feature.money.domain.AmountChange
import com.menash.myself.feature.money.domain.AmountHistory
import com.menash.myself.feature.money.domain.Asset
import com.menash.myself.feature.money.domain.AssetKind
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.Card
import com.menash.myself.feature.money.domain.Category
import com.menash.myself.feature.money.domain.ClosedMonth
import com.menash.myself.feature.money.domain.Currency
import com.menash.myself.feature.money.domain.Debt
import com.menash.myself.feature.money.domain.Donation
import com.menash.myself.feature.money.domain.ExpenseClass
import com.menash.myself.feature.money.domain.FixedExpense
import com.menash.myself.feature.money.domain.Frequency
import com.menash.myself.feature.money.domain.FundKind
import com.menash.myself.feature.money.domain.Income
import com.menash.myself.feature.money.domain.InstallmentPurchase
import com.menash.myself.feature.money.domain.MerchantMemory
import com.menash.myself.feature.money.domain.MoneyItems
import com.menash.myself.feature.money.domain.MonthSnapshot
import com.menash.myself.feature.money.domain.PensionFund
import com.menash.myself.feature.money.domain.PeriodicBudget
import com.menash.myself.feature.money.domain.Saving
import com.menash.myself.feature.money.domain.Subscription
import com.menash.myself.feature.money.domain.VariableBudget
import com.menash.myself.feature.money.domain.amountFor
import com.menash.myself.feature.money.domain.chargeYears
import com.menash.myself.feature.money.domain.monthlyReserve
import com.menash.myself.feature.money.importer.ImportIds
import com.menash.myself.feature.money.importer.ImportMemory
import com.menash.myself.feature.money.importer.RowStatus
import com.menash.myself.feature.money.importer.Source
import com.menash.myself.feature.money.importer.StatementRow
import com.menash.myself.feature.money.importer.StoredTransaction
import com.menash.myself.feature.money.importer.monthLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class ExportTablesTest {

    private val today = LocalDate.of(2026, 12, 25)
    private val month = YearMonth.of(2026, 12)
    private val card = Card("card-demo", "ויזה דמו", 10)
    private val food = Category("current-1", "מזון", ExpenseClass.CURRENT)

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
    fun hoursSheet_oneRowPerReportedDayOrPunch() {
        val sheet = exportSheets(filled()).single { it.name == "שעות עבודה" }
        assertEquals(listOf("תאריך", "סוג", "כניסה", "יציאה", "שעות", "הערה"), sheet.header)
        assertEquals(4, sheet.rows.size)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 24)), sheet.rows[0][0])
        assertEquals(ExportCell.Text("עבודה"), sheet.rows[0][1])
        assertEquals(ExportCell.Text("08:00"), sheet.rows[0][2])
        assertEquals(ExportCell.Text("12:00"), sheet.rows[0][3])
        assertEquals(ExportCell.Duration(240), sheet.rows[0][4])
        assertEquals(ExportCell.Text("יום של דנה"), sheet.rows[0][5])
        assertEquals(ExportCell.Text("13:00"), sheet.rows[1][2])
        assertNull(sheet.rows[1][3])
        assertNull(sheet.rows[1][4])
        assertNull(sheet.rows[1][5])
        assertEquals(ExportCell.Duration(90), sheet.rows[2][4])
        assertEquals(ExportCell.Text("חופש"), sheet.rows[3][1])
    }

    @Test
    fun badPunch_exitNotAfterEntry_leavesHoursEmptyAndKeepsTimes() {
        val day = WorkDay(
            LocalDate.of(2026, 12, 18), DayType.WORK,
            punches = listOf(
                Punch(LocalTime.of(17, 0), LocalTime.of(9, 0)),
                Punch(LocalTime.of(10, 0), LocalTime.of(10, 0)),
            ),
        )
        val sheet = exportSheets(empty().copy(hours = HoursData(days = mapOf(day.date to day)))).single()
        assertEquals(2, sheet.rows.size)
        assertEquals(ExportCell.Text("17:00"), sheet.rows[0][2])
        assertEquals(ExportCell.Text("09:00"), sheet.rows[0][3])
        assertNull(sheet.rows[0][4])
        assertEquals(ExportCell.Text("10:00"), sheet.rows[1][2])
        assertEquals(ExportCell.Text("10:00"), sheet.rows[1][3])
        assertNull(sheet.rows[1][4])
    }

    @Test
    fun learningSheet_oneRowPerVideo() {
        val sheet = exportSheets(filled()).single { it.name == "למידה" }
        assertEquals(listOf("תאריך", "כותרת", "נושא", "מה למדתי", "מקור", "קישור"), sheet.header)
        assertEquals(ExportCell.Date(LocalDate.of(2026, 12, 21)), sheet.rows[0][0])
        assertEquals(ExportCell.Text("שיעור של דנה"), sheet.rows[0][1])
        assertEquals(ExportCell.Text("כסף"), sheet.rows[0][2])
        assertEquals(ExportCell.Text("לשמור קבלות"), sheet.rows[0][3])
        assertEquals(ExportCell.Text("מצאתי לבד"), sheet.rows[0][4])
        assertEquals(ExportCell.Text("https://example.test/dana"), sheet.rows[0][5])
        assertEquals(ExportCell.Text("אינסטינקט"), sheet.rows[1][4])
    }

    @Test
    fun rule1_emptySheetsAreLeftOut_andAllEmptyIsAnEmptyList() {
        assertEquals(emptyList<ExportSheet>(), exportSheets(empty()))
        val onlyLessons = empty().copy(lessons = lessons())
        assertEquals(listOf("למידה"), exportSheets(onlyLessons).map { it.name })
    }

    @Test
    fun rule2_amountsDatesAndNumbers_neverThroughDouble() {
        val sheets = exportSheets(filled())
        val plan = sheets.single { it.name == "תכנון" }
        assertTrue(plan.rows[0][2] is ExportCell.Amount)
        assertTrue(plan.rows[2][2] is ExportCell.Number)
        assertEquals(ExportCell.Text("USD"), plan.rows[2][3])
        sheets.forEach { sheet ->
            sheet.rows.forEach { row ->
                row.forEach { cell ->
                    if (cell is ExportCell.Number) assertFalse(cell.value.toPlainString().contains('E'))
                }
            }
        }
        assertEquals(ExportCell.Text("2026-12"), sheets.single { it.name == "תנועות" }.rows[0][1])
        assertTrue(sheets.single { it.name == "חובות" }.rows[0][2] is ExportCell.Date)
        assertTrue(sheets.single { it.name == "טעינות רכב" }.rows[0][3] is ExportCell.Number)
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
        val input = filled()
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
    fun rule6_hoursRowsFollowPunchesWithoutDeductingABreak() {
        val sheet = exportSheets(filled()).single { it.name == "שעות עבודה" }
        assertEquals(240, (sheet.rows[0][4] as ExportCell.Duration).minutes)
        assertEquals(punchMinutes(LocalTime.of(8, 0), LocalTime.of(12, 0)), 240)
        assertNull(sheet.rows[1][3])
        assertNull(sheet.rows[1][4])
        assertEquals(90, (sheet.rows[2][4] as ExportCell.Duration).minutes)
        assertEquals("יום של דנה", (sheet.rows[0][5] as ExportCell.Text).value)
        assertNull(sheet.rows[1][5])
    }

    @Test
    fun rule7_newestFirstWhereAsked_chargesFollowTheChargingScreen_restStayStored() {
        val sheets = exportSheets(filled())
        val txDates = sheets.single { it.name == "תנועות" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(txDates.sortedDescending(), txDates)
        val donationDates = sheets.single { it.name == "תרומות" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(donationDates.sortedDescending(), donationDates)
        val closed = sheets.single { it.name == "חודשים סגורים" }.rows.map { (it[0] as ExportCell.Text).value }
        assertEquals(listOf("2026-11", "2026-10"), closed)
        val hourDates = sheets.single { it.name == "שעות עבודה" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(hourDates.sortedDescending(), hourDates)
        val lessonDates = sheets.single { it.name == "למידה" }.rows.map { (it[0] as ExportCell.Date).value }
        assertEquals(lessonDates.sortedDescending(), lessonDates)
        val chargeDates = sheets.single { it.name == "טעינות רכב" }.rows.map { it[1] }
        val screen = chargeYears(charges()).flatMap { year -> year.charges.map { charge -> charge.date?.let { ExportCell.Date(it) } } }
        assertEquals(screen, chargeDates)
        val planNames = sheets.single { it.name == "תכנון" }.rows.map { (it[1] as ExportCell.Text).value }
        assertEquals(listOf("משכורת של דנה", "שכירות דמו", "כלי דמו", "מזון דמו", "חגים דמו"), planNames)
    }

    @Test
    fun rule8_enumWordsMatchTheApp() {
        val sheets = exportSheets(filled())
        assertEquals("פעם בשנה", (sheets.single { it.name == "תכנון" }.rows[1][4] as ExportCell.Text).value)
        assertEquals("השתלמות", fundWord())
        assertEquals("Claude", lessonClaude())
        assertEquals("מחלה", sickWord())
        assertEquals("התחייבות", liabilityWord())
        assertEquals("כאל", calWord())
        assertEquals("גמל", gemelWord())
        assertEquals("בנק הפועלים", hapoalimWord())
        assertEquals("וואן זירו", oneZeroWord())
        assertEquals("השתלמות", learningDayWord())
        assertEquals("יום בחירה", choiceWord())
        assertEquals("היעדרות", absentWord())
        assertEquals("הכנסה", incomeStateWord())
        assertEquals("משכורת של דנה", incomeCategoryWord())
        assertEquals("לא נספר בתקציב", notCountedWord())
        assertEquals("ממתינה לחיוב", pendingWord())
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

    private fun fundWord(): String {
        val fund = pension().copy(kind = FundKind.HISHTALMUT)
        val input = filled().copy(money = filled().money.copy(pensionFunds = listOf(fund), items = filled().money.items.copy(savings = emptyList()), assets = emptyList()))
        return (exportSheets(input).single { it.name == "חסכונות ונכסים" }.rows[0][0] as ExportCell.Text).value
    }

    private fun lessonClaude(): String {
        val lesson = lessons()[0].copy(source = LessonSource.CLAUDE)
        return (exportSheets(empty().copy(lessons = listOf(lesson))).single().rows[0][4] as ExportCell.Text).value
    }

    private fun sickWord(): String {
        val day = WorkDay(LocalDate.of(2026, 12, 2), DayType.SICK)
        val input = empty().copy(hours = HoursData(days = mapOf(day.date to day)))
        return (exportSheets(input).single().rows[0][1] as ExportCell.Text).value
    }

    private fun liabilityWord(): String {
        val asset = asset().copy(kind = AssetKind.LIABILITY)
        val input = empty().copy(money = MoneyData(assets = listOf(asset)))
        return (exportSheets(input).single().rows[0][0] as ExportCell.Text).value
    }

    private fun calWord(): String {
        val row = line("cal-1", LocalDate.of(2026, 12, 1), "CAL DEMO", Money(100), Source.CAL, "cal-0000")
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][5] as ExportCell.Text).value
    }

    private fun gemelWord(): String {
        val fund = pension().copy(kind = FundKind.GEMEL)
        val input = empty().copy(money = MoneyData(pensionFunds = listOf(fund)))
        return (exportSheets(input).single().rows[0][0] as ExportCell.Text).value
    }

    private fun hapoalimWord(): String {
        val row = line("hp-1", LocalDate.of(2026, 12, 1), "BANK DEMO", Money(100), Source.HAPOALIM, "hapoalim")
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][5] as ExportCell.Text).value
    }

    private fun oneZeroWord(): String {
        val row = line("oz-1", LocalDate.of(2026, 12, 1), "ZERO DEMO", Money(100), Source.ONE_ZERO, "onezero-ILS")
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][5] as ExportCell.Text).value
    }

    private fun dayWord(type: DayType): String {
        val day = WorkDay(LocalDate.of(2026, 12, 3), type)
        return (exportSheets(empty().copy(hours = HoursData(days = mapOf(day.date to day)))).single().rows[0][1] as ExportCell.Text).value
    }

    private fun learningDayWord() = dayWord(DayType.LEARNING)
    private fun choiceWord() = dayWord(DayType.CHOICE)
    private fun absentWord() = dayWord(DayType.ABSENT)

    private fun incomeStateWord(): String {
        val row = line("inc-line", LocalDate.of(2026, 12, 5), "SALARY DEMO", Money(-100_00), Source.HAPOALIM, "hapoalim", categoryId = "inc-dana")
        val input = empty().copy(
            money = MoneyData(items = MoneyItems(incomes = listOf(income()))),
            transactions = listOf(row),
        )
        return (exportSheets(input).single { it.name == "תנועות" }.rows[0][6] as ExportCell.Text).value
    }

    private fun incomeCategoryWord(): String {
        val row = line("inc-line", LocalDate.of(2026, 12, 5), "SALARY DEMO", Money(-100_00), Source.HAPOALIM, "hapoalim", categoryId = "inc-dana")
        val input = empty().copy(
            money = MoneyData(items = MoneyItems(incomes = listOf(income()))),
            transactions = listOf(row),
        )
        return (exportSheets(input).single { it.name == "תנועות" }.rows[0][4] as ExportCell.Text).value
    }

    private fun notCountedWord(): String {
        val row = line("trade-1", LocalDate.of(2026, 12, 6), "ניירות ערך דמו", Money(50_00), Source.ONE_ZERO, "onezero-ILS")
            .let { it.copy(row = it.row.copy(operation = "ניירות ערך")) }
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][6] as ExportCell.Text).value
    }

    private fun pendingWord(): String {
        val row = line("pend-1", LocalDate.of(2026, 12, 7), "PENDING DEMO", Money(30_00), status = RowStatus.PENDING)
        return (exportSheets(empty().copy(transactions = listOf(row))).single().rows[0][6] as ExportCell.Text).value
    }

    private fun empty() = ExportInput(MoneyData(), emptyList(), ImportMemory(), HoursData(), emptyList(), today)

    private fun filled() = ExportInput(
        money = MoneyData(
            items = MoneyItems(
                incomes = listOf(income()),
                fixedExpenses = listOf(fixed()),
                subscriptions = listOf(subscription()),
                variableBudgets = listOf(variable()),
                installments = listOf(installment()),
                periodicBudgets = listOf(periodic()),
                debts = listOf(debt()),
                savings = listOf(saving()),
            ),
            assets = listOf(asset()),
            categories = listOf(food),
            donations = donations(),
            closedMonths = closedMonths(),
            pensionFunds = listOf(pension()),
            charges = charges(),
            bankAccounts = listOf(bankAccount()),
        ),
        transactions = transactions(),
        memory = ImportMemory(
            merchants = MerchantMemory(mapOf(ImportIds.merchantKey("GROCERY DEMO") to "current-1")),
            aliases = mapOf(ImportIds.merchantKey("GROCERY DEMO") to "מכולת של דנה"),
        ),
        hours = HoursData(days = hours()),
        lessons = lessons(),
        today = today,
    )

    private fun history(agorot: Long, from: YearMonth = YearMonth.of(2026, 1)) =
        AmountHistory(listOf(AmountChange(from, Money(agorot))))

    private fun income() = Income("inc-dana", "משכורת של דנה", history(15_000_00))
    private fun fixed() = FixedExpense("fx-rent", "שכירות דמו", history(3_600_00), Frequency.YEARLY, card, java.time.Month.DECEMBER, categoryId = "current-1")
    private fun subscription() = Subscription("sub-tool", "כלי דמו", history(20_00), Currency.USD, Frequency.MONTHLY, LocalDate.of(2026, 1, 12), card)
    private fun variable() = VariableBudget("var-food", "מזון דמו", history(3_000_00), card, categoryId = "current-1")
    private fun periodic() = PeriodicBudget("per-holidays", "current-1", "חגים דמו", Money(4_800_00), YearMonth.of(2026, 1))
    private fun installment() = InstallmentPurchase("inst-fridge", "מקרר של דנה", Money(60_000), month, 6, YearMonth.of(2026, 11), card)
    private fun debt() = Debt("debt-demo", "קופת דמו", Money(24_000_00), LocalDate.of(2026, 11, 30), BigDecimal("3.5"), 12, Money(2_000_00))
    private fun bankAccount() = BankAccount(
        "bank-dana", "עו״ש של דנה", Money(-1_250_00), LocalDate.of(2026, 12, 20),
        Money(5_000_00), BigDecimal("8.5"), BigDecimal("0.1"),
    )
    private fun saving() = Saving("save-dana", "חיסכון של דנה", Money(500_00), Money(12_000_00))
    private fun asset() = Asset("asset-demo", "עובר ושב דמו", "bank", Money(8_000_00), AssetKind.ASSET, true, LocalDate.of(2026, 12, 1))
    private fun pension() = PensionFund(
        "fund-demo", FundKind.PENSION, "קרן דמו", Money(50_000_00), Money(40_000_00), Money(800_00),
        BigDecimal("0.5"), BigDecimal.ZERO, LocalDate.of(2019, 3, 1), LocalDate.of(2026, 11, 15),
    )

    private fun donations() = listOf(
        Donation("don-old", LocalDate.of(2026, 10, 2), Money(50_00), "קופה ישנה"),
        Donation("don-new", LocalDate.of(2026, 12, 10), Money(180_00), "עמותת דמו", submittedForTaxRefund = true),
    )

    private fun closedMonths() = listOf(
        closed(YearMonth.of(2026, 10), 9_000_00, 8_000_00),
        closed(YearMonth.of(2026, 11), 10_000_00, 7_000_00),
    )

    private fun closed(month: YearMonth, income: Long, expenses: Long) = ClosedMonth(
        month, MonthSnapshot(month, Money(income), Money(expenses)), emptyMap(), emptyMap(), emptyMap(), emptyMap(), month.atEndOfMonth(),
    )

    private fun charges() = listOf(
        CarCharge("charge-new", 2026, LocalDate.of(2026, 12, 4), 2, BigDecimal("1.05"), BigDecimal("40.125"), Money(12_00), "חניון דמו"),
        CarCharge("charge-old", 2025, null, 1, BigDecimal("1.20"), BigDecimal("10"), Money.ZERO, "חניון ישן"),
    )

    private fun hours() = mapOf(
        LocalDate.of(2026, 12, 20) to WorkDay(LocalDate.of(2026, 12, 20), DayType.VACATION),
        LocalDate.of(2026, 12, 22) to WorkDay(LocalDate.of(2026, 12, 22), DayType.WORK, manualMinutes = 90, note = "ידני"),
        LocalDate.of(2026, 12, 24) to WorkDay(
            LocalDate.of(2026, 12, 24), DayType.WORK,
            punches = listOf(Punch(LocalTime.of(8, 0), LocalTime.of(12, 0)), Punch(LocalTime.of(13, 0))),
            note = "יום של דנה",
        ),
    )

    private fun lessons() = listOf(
        Lesson("les-old", "https://example.test/old", null, "ישן", LocalDate.of(2026, 12, 1), "כללי", "", LessonSource.INSTINCT, 1),
        Lesson("les-new", "https://example.test/dana", null, "שיעור של דנה", LocalDate.of(2026, 12, 21), "כסף", "לשמור קבלות", LessonSource.SELF, 2),
    )

    private fun transactions() = listOf(
        line("tx-old", LocalDate.of(2026, 12, 2), "CAFE DEMO", Money(4_00), categoryId = "current-1"),
        line("tx-fx", LocalDate.of(2026, 12, 8), "FX DEMO", null, status = RowStatus.WAITING_FX),
        line("tx-new", LocalDate.of(2026, 12, 20), "GROCERY DEMO", Money(12_50)),
    )

    private fun line(
        id: String,
        date: LocalDate,
        description: String,
        charge: Money?,
        source: Source = Source.MAX,
        sourceId: String = "max-0000",
        status: RowStatus = RowStatus.COUNTED,
        categoryId: String? = null,
    ) = StoredTransaction(
        StatementRow(id, source, sourceId, date, date, description, charge = charge, status = status),
        categoryId,
    )
}
