package com.menash.myself.feature.money.domain

/** One coverage and how many policies give it to each person, in the order of [CoverageMatrix.people]. */
data class CoverageRow(val coverage: Coverage, val counts: List<Int>) {
    val duplicate: Boolean get() = counts.any { it > 1 }
}

/** Who is covered for what. Only coverages at least one policy gives; duplicates first. */
data class CoverageMatrix(val people: List<String>, val rows: List<CoverageRow>)

private val aboutPeople = Coverage.entries - setOf(Coverage.CAR_THIRD_PARTY, Coverage.CAR_DAMAGE, Coverage.HOME)

/** People as the policies name them, the one with the most coverages first. Car and home cover is not about a person. */
fun coverageMatrix(policies: List<InsurancePolicy>): CoverageMatrix {
    fun count(person: String, coverage: Coverage) = policies.count { person in it.insured && coverage in it.coverages }
    val people = policies.filter { policy -> policy.coverages.any { it in aboutPeople } }
        .flatMap { it.insured }.distinct()
        .sortedByDescending { person -> aboutPeople.count { count(person, it) > 0 } }
    val rows = aboutPeople.map { coverage -> CoverageRow(coverage, people.map { count(it, coverage) }) }
        .filter { row -> row.counts.any { it > 0 } }
        .sortedByDescending { it.duplicate }
    return CoverageMatrix(people, rows)
}
