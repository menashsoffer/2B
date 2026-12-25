package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import java.time.LocalDate

data class KindCost(val kind: InsuranceKind, val monthly: Money, val count: Int)
data class PersonCost(val person: String, val monthly: Money, val policyIds: List<String>)
data class Overlap(val person: String, val coverage: Coverage, val policyIds: List<String>)

data class InsuranceSnapshot(
    val monthly: Money,                 // sum of monthlyPremium
    val yearly: Money,                  // monthly × 12
    val byPerson: List<PersonCost>,     // a policy on several people counts in full for each; order of first appearance in the input
    val byKind: List<KindCost>,         // most expensive first, ties by enum order
    val overlaps: List<Overlap>,        // same person + same coverage in 2+ policies; sorted by person (first appearance), then Coverage enum order; policyIds in input order
    val renewingSoon: List<InsurancePolicy>, // today <= renewsOn <= today + 60 days, nearest first, ties by id
    val pastRenewal: List<InsurancePolicy>,  // renewsOn < today, oldest first, ties by id
    val stale: List<InsurancePolicy>,        // lastUpdated before today minus 12 months, input order
)

fun insuranceSnapshot(policies: List<InsurancePolicy>, today: LocalDate): InsuranceSnapshot {
    require(policies.map { it.id }.distinct().size == policies.size) { "Policy ids must be unique" }
    val monthly = sumMoney(policies.map { it.monthlyPremium })
    val horizon = today.plusDays(60)
    return InsuranceSnapshot(
        monthly = monthly,
        yearly = Money(Math.multiplyExact(monthly.agorot, 12L)),
        byPerson = personCosts(policies),
        byKind = kindCosts(policies),
        overlaps = coverageOverlaps(policies),
        renewingSoon = policies.filter { policy ->
            val renewsOn = policy.renewsOn
            renewsOn != null && !renewsOn.isBefore(today) && !renewsOn.isAfter(horizon)
        }.sortedWith(compareBy<InsurancePolicy> { it.renewsOn }.thenBy { it.id }),
        pastRenewal = policies.filter { policy ->
            policy.renewsOn != null && policy.renewsOn.isBefore(today)
        }.sortedWith(compareBy<InsurancePolicy> { it.renewsOn }.thenBy { it.id }),
        stale = policies.filter { it.lastUpdated.isBefore(today.minusMonths(12)) },
    )
}

private fun personCosts(policies: List<InsurancePolicy>): List<PersonCost> {
    val byPerson = LinkedHashMap<String, MutableList<InsurancePolicy>>()
    for (policy in policies) {
        for (person in policy.insured) {
            byPerson.getOrPut(person) { mutableListOf() }.add(policy)
        }
    }
    return byPerson.map { (person, owned) ->
        PersonCost(person, sumMoney(owned.map { it.monthlyPremium }), owned.map { it.id })
    }
}

private fun kindCosts(policies: List<InsurancePolicy>): List<KindCost> =
    policies.groupBy { it.kind }
        .map { (kind, group) -> KindCost(kind, sumMoney(group.map { it.monthlyPremium }), group.size) }
        .sortedWith(compareByDescending<KindCost> { it.monthly }.thenBy { it.kind.ordinal })

private fun coverageOverlaps(policies: List<InsurancePolicy>): List<Overlap> {
    val people = LinkedHashSet<String>()
    policies.forEach { people.addAll(it.insured) }
    val overlaps = ArrayList<Overlap>()
    for (person in people) {
        for (coverage in Coverage.entries) {
            val ids = policies.filter { person in it.insured && coverage in it.coverages }.map { it.id }
            if (ids.size >= 2) overlaps.add(Overlap(person, coverage, ids))
        }
    }
    return overlaps
}
