package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import java.time.LocalDate

/** What a policy is, as the screen groups them. [SUPPLEMENTARY] is the kupa's own plan (שב"ן, e.g. מושלם / זהב). */
enum class InsuranceKind {
    HEALTH, SUPPLEMENTARY, LIFE, LONG_TERM_CARE, CRITICAL_ILLNESS, DISABILITY, DENTAL,
    CAR_MANDATORY, CAR_COMPREHENSIVE, HOME_STRUCTURE, HOME_CONTENTS, MORTGAGE_LIFE, TRAVEL, OTHER,
}

/**
 * What a policy pays for. Two policies that name the same coverage for the same person overlap,
 * which is how duplicate health cover is found. A fixed list, so the check does not depend on wording.
 */
enum class Coverage {
    SURGERY_ISRAEL, SURGERY_ABROAD, TRANSPLANTS, DRUGS_OUTSIDE_BASKET, SPECIALISTS, TESTS,
    ALTERNATIVE_MEDICINE, DENTAL, CRITICAL_ILLNESS, LONG_TERM_CARE, DEATH, DISABILITY,
    CAR_THIRD_PARTY, CAR_DAMAGE, HOME, TRAVEL_MEDICAL,
}

/**
 * One insurance policy. [insured] are the people it covers, by first name as typed ("מנש", "מורן", "ילד 1").
 * [monthlyPremium] is today's monthly cost; a yearly policy is entered divided by 12.
 * [renewsOn] is the next renewal or end date, when known. [lastUpdated] is when the details were checked.
 */
data class InsurancePolicy(
    val id: String,
    val kind: InsuranceKind,
    val insurer: String,
    val name: String,
    val insured: List<String>,
    val monthlyPremium: Money,
    val coverages: Set<Coverage>,
    val renewsOn: LocalDate?,
    val lastUpdated: LocalDate,
    val note: String = "",
) {
    init {
        requireId(id)
        require(insurer.isNotBlank()) { "insurer must not be blank" }
        require(insured.isNotEmpty() && insured.all { it.isNotBlank() }) { "insured must name at least one person" }
        require(insured.distinct().size == insured.size) { "insured must not repeat a person" }
        require(monthlyPremium >= Money.ZERO) { "monthlyPremium must not be negative" }
    }
}
