package com.menash.myself.feature.money.data

import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import java.time.LocalDate

/** insurancePolicies/{id}: coverages are enum names, sorted by enum order on write. */
internal object InsuranceDocuments {
    fun encode(policy: InsurancePolicy): Map<String, Any> = buildMap {
        put("kind", policy.kind.name)
        put("insurer", policy.insurer)
        put("name", policy.name)
        put("note", policy.note)
        put("insured", policy.insured)
        put("monthlyPremium", policy.monthlyPremium.agorot)
        put("coverages", Coverage.entries.filter { it in policy.coverages }.map { it.name })
        policy.renewsOn?.let { put("renewsOn", it.toString()) }
        put("lastUpdated", policy.lastUpdated.toString())
    }

    fun policy(id: String, data: Map<String, Any?>): InsurancePolicy {
        val doc = MoneyDoc(data)
        return InsurancePolicy(
            id = id,
            kind = doc.enumOrNull("kind", InsuranceKind.entries) ?: InsuranceKind.OTHER,
            insurer = doc.string("insurer"),
            name = doc.string("name"),
            insured = strings(data, "insured"),
            monthlyPremium = doc.money("monthlyPremium"),
            coverages = coverages(data),
            renewsOn = doc.stringOrNull("renewsOn")?.let(LocalDate::parse),
            lastUpdated = LocalDate.parse(doc.string("lastUpdated")),
            note = doc.string("note"),
        )
    }

    private fun strings(data: Map<String, Any?>, key: String): List<String> {
        val raw = requireNotNull(data[key] as? List<*>) { "Missing list field '$key'" }
        return raw.map { requireNotNull(it as? String) { "Malformed list field '$key'" } }
    }

    private fun coverages(data: Map<String, Any?>): Set<Coverage> =
        strings(data, "coverages").mapNotNull { name -> Coverage.entries.firstOrNull { it.name == name } }.toSet()
}
