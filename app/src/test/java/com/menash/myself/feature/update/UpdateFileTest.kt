package com.menash.myself.feature.update

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.Punch
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.money.ImportInbox
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.ChargeSource
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.afterTaxIls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** The smallest xlsx that holds [rows] as inline text, with numbers as numbers. */
internal fun xlsx(sheet: String, rows: List<List<Any>>): ByteArray {
    fun esc(text: String) = text.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;")
    val cells = rows.joinToString("") { row ->
        "<row>" + row.joinToString("") { cell ->
            if (cell is Number) "<c><v>$cell</v></c>" else "<c t=\"inlineStr\"><is><t>${esc(cell.toString())}</t></is></c>"
        } + "</row>"
    }
    val main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    val rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
    val parts = mapOf(
        "xl/workbook.xml" to "<workbook xmlns=\"$main\" xmlns:r=\"$rel\"><sheets><sheet name=\"$sheet\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>",
        "xl/_rels/workbook.xml.rels" to "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"$rel/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>",
        "xl/worksheets/sheet1.xml" to "<worksheet xmlns=\"$main\"><sheetData>$cells</sheetData></worksheet>",
    )
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        parts.forEach { (name, xml) -> zip.putNextEntry(ZipEntry(name)); zip.write(xml.toByteArray()); zip.closeEntry() }
    }
    return out.toByteArray()
}

/** Every value here is made up. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UpdateFileTest {
    private val head = listOf<Any>("2B-UPDATE", 1)
    private val charge = listOf<Any>(
        "charge", "sheet-2026-1",
        """{"year":2026,"order":1,"pricePerKwh":"1.015","kwh":"20.5","parking":500,"place":"חניון לדוגמה","source":"SHEET"}""",
    )
    private val day = listOf<Any>(
        "day", "2026-12-02",
        """{"type":"WORK","punches":[{"in":"07:30","out":"15:30"},{"in":"17:00"}],"note":"דוגמה","shortFast":false}""",
    )
    private val settings = listOf<Any>(
        "hoursSettings", "current",
        """{"start":"2026-12-01","annualMinutes":124800,"dailyMinutes":480,"holidayEveMinutes":480,"cholHamoedMinutes":480,
            "breakMinutes":0,"overtimeQuotaMinutes":2400,"windowStart":"07:00","windowEnd":"19:00","monthlyTargets":{"2026-12":10000}}""",
    )

    private fun read(vararg rows: List<Any>) = readUpdate(xlsx("2B", rows.toList()))

    @Test fun readsChargesDaysAndSettings() {
        val expected = UpdateFile(
            charges = listOf(
                CarCharge("sheet-2026-1", 2026, null, 1, BigDecimal("1.015"), BigDecimal("20.5"), Money(500), "חניון לדוגמה", ChargeSource.SHEET),
            ),
            days = listOf(
                WorkDay(
                    LocalDate.of(2026, 12, 2), DayType.WORK,
                    listOf(Punch(LocalTime.of(7, 30), LocalTime.of(15, 30)), Punch(LocalTime.of(17, 0))), note = "דוגמה",
                ),
            ),
            settings = HoursSettings(monthlyTargets = mapOf(YearMonth.of(2026, 12) to 10_000)),
        )
        assertEquals(ReadUpdate.Ready(expected), read(head, charge, day, settings))
    }

    @Test fun bankFilesAreNotUpdates() {
        assertNull(readUpdate(byteArrayOf()))
        assertNull(readUpdate("not a workbook".toByteArray()))
        assertNull(readUpdate(xlsx("עו\"ש", listOf(head, charge))))
        assertNull(readUpdate(xlsx("2B", listOf(listOf("תאריך", "סכום")))))
        assertNull(readUpdate(ByteArray(1024 * 1024 + 1)))
    }

    @Test fun oneBrokenRowRefusesTheWholeFile() {
        val broken = listOf(
            listOf("charge", "x", "{not json"),
            listOf("charge", "x", """{"year":2026}"""),
            listOf("charge", "x"),
            listOf("day", "2.12.2026", """{"type":"WORK"}"""),
            listOf("day", "2026-12-03", """{"type":"PARTY"}"""),
            listOf("dream", "x", "{}"),
            charge,
        )
        broken.forEach { row -> assertEquals("$row", ReadUpdate.Unreadable, read(head, charge, row)) }
        assertEquals(ReadUpdate.Unreadable, read(listOf("2B-UPDATE", 2), charge))
    }

    @Test fun sharedFilesAreSorted() {
        val files = mapOf("a" to xlsx("2B", listOf(head, charge)), "b" to "bank".toByteArray(), "c" to xlsx("2B", listOf(head, listOf("dream", "x", "{}"))))
        val updates = UpdateInbox()
        val imports = ImportInbox()
        sortSharedFiles(listOf("a", "b", "c"), files::getValue, updates, imports)
        assertEquals(listOf("b"), imports.pending.value)
        assertEquals(2, updates.pending.value.size)
        updates.done()
        assertEquals(listOf(ReadUpdate.Unreadable), updates.pending.value)
    }

    @Test fun onlyDifferencesArePlanned() {
        val file = (read(head, charge, day, settings) as ReadUpdate.Ready).file
        val fresh = planUpdate(file, emptyList(), emptyMap(), HoursSettings())
        assertEquals(1, fresh.charges.added)
        assertEquals(1, fresh.days.added)
        assertEquals(Money(2_581), fresh.chargesTotal)
        val changed = planUpdate(file, listOf(file.charges[0].copy(place = "אחר")), file.days.associateBy { it.date }, file.settings!!)
        assertEquals(1, changed.charges.replaced)
        assertEquals(0, changed.charges.added)
        assertTrue(changed.days.write.isEmpty())
        assertNull(changed.settings)
        assertTrue(planUpdate(file, file.charges, file.days.associateBy { it.date }, file.settings).isEmpty)
    }

    @Test fun readsAndPlansInsurancePolicies() {
        fun policy(kind: String = "HEALTH", coverages: String = "\"TRANSPLANTS\"", id: String = "demo-1") = listOf<Any>(
            "insurancePolicy", id,
            """{"kind":"$kind","insurer":"חברה לדוגמה","name":"תוכנית","note":"","insured":["דנה"],"monthlyPremium":1250,
                "coverages":[$coverages],"renewsOn":"2027-11-30","lastUpdated":"2026-12-25"}""",
        )
        val expected = InsurancePolicy(
            "demo-1", InsuranceKind.HEALTH, "חברה לדוגמה", "תוכנית", listOf("דנה"), Money(1_250),
            setOf(Coverage.TRANSPLANTS), LocalDate.of(2027, 11, 30), LocalDate.of(2026, 12, 25),
        )
        val file = (read(head, policy()) as ReadUpdate.Ready).file
        assertEquals(listOf(expected), file.policies)
        val fresh = planUpdate(file, emptyList(), emptyMap(), HoursSettings())
        assertEquals(1, fresh.policies.added)
        assertTrue(!fresh.isEmpty)
        val changed = planUpdate(file, emptyList(), emptyMap(), HoursSettings(), policies = listOf(expected.copy(note = "אחר")))
        assertEquals(1, changed.policies.replaced)
        assertTrue(planUpdate(file, emptyList(), emptyMap(), HoursSettings(), policies = file.policies).isEmpty)
        assertEquals(ReadUpdate.Unreadable, read(head, policy(), policy()))
        assertEquals(ReadUpdate.Unreadable, read(head, policy(kind = "PET")))
        assertEquals(ReadUpdate.Unreadable, read(head, policy(coverages = "\"TRANSPLANTS\",\"PETS\"")))
    }

    @Test fun readsAndPlansInvestments() {
        val rows = listOf(
            listOf<Any>("investTrade", "t002", """{"symbol":"ETF1","kind":"LONG_TERM","buyDate":"2026-02-03","buyCostCents":400000,"buyFeesCents":0,"quantity":"10"}"""),
            listOf<Any>("investTrade", "t003", """{"symbol":"STK1","kind":"TRADING","buyDate":"2026-03-04","buyCostCents":250000,"buyFeesCents":0,"quantity":"12.5",
                "saleDate":"2026-03-20","saleProceedsCents":275000,"saleFeesCents":0,"taxIls":6000,"usdIlsAtSale":"3.61"}"""),
            listOf<Any>("investFlow", "f002", """{"date":"2026-01-15","ils":2000000,"usdCents":550000}"""),
            listOf<Any>("investEvent", "e002", """{"date":"2026-04-30","kind":"DIVIDEND","ils":4250,"symbol":"ETF1"}"""),
            listOf<Any>("chomeshPayment", "p001", """{"date":"2026-07-01","amount":15000}"""),
            listOf<Any>("investQuote", "quote", """{"asOf":"2026-10-20","prices":{"ETF1":"44.12"},"cashCents":100,"usdIls":"3.4","benchmarks":{}}"""),
        )
        val file = (read(head, *rows.toTypedArray()) as ReadUpdate.Ready).file
        assertEquals(2, file.investments.trades.size)
        // 250 $ × 3.61 = 902.50 ₪, minus 60 ₪ tax
        assertEquals(Money(84_250), file.investments.trades[1].afterTaxIls())
        val fresh = planUpdate(file, emptyList(), emptyMap(), HoursSettings())
        assertEquals(5, fresh.investments.rows)
        assertTrue(fresh.investments.quote != null && !fresh.isEmpty)
        val again = planUpdate(file, emptyList(), emptyMap(), HoursSettings(), file.investments)
        assertTrue(again.isEmpty)
        assertEquals(ReadUpdate.Unreadable, read(head, rows[0], rows[0]))
        assertEquals(ReadUpdate.Unreadable, read(head, listOf("investEvent", "e9", """{"date":"2026-04-30","kind":"BONUS","ils":1}""")))
    }
}
