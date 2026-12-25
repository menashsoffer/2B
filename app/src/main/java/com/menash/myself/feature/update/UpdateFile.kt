package com.menash.myself.feature.update

import com.menash.myself.feature.hours.data.HoursDocuments
import com.menash.myself.feature.hours.domain.HoursSettings
import com.menash.myself.feature.hours.domain.WorkDay
import com.menash.myself.feature.money.data.ChargeDocuments
import com.menash.myself.feature.money.data.InsuranceDocuments
import com.menash.myself.feature.money.data.InvestmentDocuments
import com.menash.myself.feature.money.data.MoneyDoc
import com.menash.myself.feature.money.domain.AccountEvent
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.CashFlow
import com.menash.myself.feature.money.domain.ChomeshPayment
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.InvestmentData
import com.menash.myself.feature.money.domain.InvestmentQuote
import com.menash.myself.feature.money.domain.Trade
import com.menash.myself.feature.money.importer.Cell
import com.menash.myself.feature.money.importer.ImportException
import com.menash.myself.feature.money.importer.Sheet
import com.menash.myself.feature.money.importer.readWorkbook
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** What Claude prepared to put into the app. The format is in docs/UPDATE_FILE.md. */
data class UpdateFile(
    val charges: List<CarCharge> = emptyList(),
    val days: List<WorkDay> = emptyList(),
    val settings: HoursSettings? = null,
    /** Portfolio rows; [InvestmentData.quote] is null when the file brings no prices. */
    val investments: InvestmentData = InvestmentData(),
    val policies: List<InsurancePolicy> = emptyList(),
)

sealed interface ReadUpdate {
    data class Ready(val file: UpdateFile) : ReadUpdate

    /** Marked as an update file, but a row is broken or from a newer format. Nothing of it is used. */
    data object Unreadable : ReadUpdate
}

private const val SHEET = "2B"
private const val MARKER = "2B-UPDATE"
private const val VERSION = 1.0
private const val MAX_UPDATE_BYTES = 1024 * 1024

/** Null when this is not an update file, so a bank or card file goes on to the money import. */
fun readUpdate(bytes: ByteArray): ReadUpdate? {
    if (bytes.size > MAX_UPDATE_BYTES) return null
    val workbook = try {
        readWorkbook(bytes)
    } catch (_: ImportException) {
        return null
    }
    val sheet = workbook.sheets.firstOrNull { it.name == SHEET && it.text(0, 0) == MARKER } ?: return null
    return try {
        ReadUpdate.Ready(rows(sheet))
    } catch (_: Exception) {
        // Bad JSON, a missing field, an unknown kind or a bad date all mean the same thing here.
        ReadUpdate.Unreadable
    }
}

private fun rows(sheet: Sheet): UpdateFile {
    require((sheet.cell(0, 1) as? Cell.Number)?.value == VERSION) { "Unknown version" }
    val charges = mutableListOf<CarCharge>()
    val days = mutableListOf<WorkDay>()
    var settings: HoursSettings? = null
    val trades = mutableListOf<Trade>()
    val flows = mutableListOf<CashFlow>()
    val events = mutableListOf<AccountEvent>()
    val payments = mutableListOf<ChomeshPayment>()
    var quote: InvestmentQuote? = null
    val policies = mutableListOf<InsurancePolicy>()
    for (row in 1 until sheet.rows.size) {
        val kind = sheet.text(row, 0) ?: continue
        val id = requireNotNull(sheet.text(row, 1)) { "Missing id" }
        val data = JSONObject(requireNotNull(sheet.text(row, 2)) { "Missing data" }).toMap()
        when (kind) {
            "charge" -> charges += ChargeDocuments.charge(id, MoneyDoc(data))
            "day" -> days += HoursDocuments.day(LocalDate.parse(id).toString(), data)
            "hoursSettings" -> settings = HoursDocuments.settings(data)
            "investTrade" -> trades += InvestmentDocuments.trade(id, MoneyDoc(data))
            "investFlow" -> flows += InvestmentDocuments.flow(id, MoneyDoc(data))
            "investEvent" -> events += InvestmentDocuments.event(id, MoneyDoc(data))
            "chomeshPayment" -> payments += InvestmentDocuments.payment(id, MoneyDoc(data))
            "investQuote" -> quote = InvestmentDocuments.quote(id, data)
            "insurancePolicy" -> policies += policy(id, data)
            else -> throw IllegalArgumentException("Unknown kind")
        }
    }
    require(charges.distinctBy { it.id }.size == charges.size && days.distinctBy { it.date }.size == days.size) { "Repeated id" }
    require(listOf(trades.map { it.id }, flows.map { it.id }, events.map { it.id }, payments.map { it.id }, policies.map { it.id }).all { it.distinct().size == it.size }) { "Repeated id" }
    return UpdateFile(charges, days, settings, InvestmentData(trades, flows, events, payments, quote), policies)
}

/** Stored documents drop a kind or coverage this version does not know. A file must not, or an overlap would go missing unseen. */
private fun policy(id: String, data: Map<String, Any?>): InsurancePolicy {
    val policy = InsuranceDocuments.policy(id, data)
    require(policy.kind.name == data["kind"]) { "Unknown insurance kind" }
    require(policy.coverages.size == (data["coverages"] as List<*>).size) { "Unknown or repeated coverage" }
    return policy
}

private fun Sheet.text(row: Int, col: Int): String? = (cell(row, col) as? Cell.Text)?.value

private fun JSONObject.toMap(): Map<String, Any?> = keys().asSequence().associateWith { plain(get(it)) }

private fun plain(value: Any?): Any? = when (value) {
    is JSONObject -> value.toMap()
    is JSONArray -> (0 until value.length()).map { plain(value.get(it)) }
    JSONObject.NULL -> null
    else -> value
}
