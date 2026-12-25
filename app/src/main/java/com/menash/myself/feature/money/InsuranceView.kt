package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.InsuranceSnapshot
import com.menash.myself.feature.money.domain.insuranceSnapshot
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/** "ביטוחים": [snapshot] is null while no policy is stored. [policies] are grouped by kind (enum order), then insurer. */
data class InsuranceView(val policies: List<InsurancePolicy>, val snapshot: InsuranceSnapshot?)

fun insuranceView(policies: List<InsurancePolicy>, today: LocalDate): InsuranceView =
    if (policies.isEmpty()) InsuranceView(emptyList(), null)
    else InsuranceView(
        policies.sortedWith(compareBy<InsurancePolicy> { it.kind.ordinal }.thenBy { it.insurer }.thenBy { it.id }),
        insuranceSnapshot(policies, today),
    )

/** The policy sheet; numbers and dates stay text until save. [insured] is names separated by commas. */
data class InsuranceDraft(
    val id: String? = null,
    val kind: InsuranceKind = InsuranceKind.HEALTH,
    val insurer: String = "",
    val name: String = "",
    val insured: String = "",
    val premium: String = "",
    val yearly: Boolean = false,
    val coverages: Set<Coverage> = emptySet(),
    val renewsOn: String = "",
    val note: String = "",
)

enum class InsuranceField { INSURER, INSURED, PREMIUM, RENEWS_ON }

val insuranceDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.uuuu").withResolverStyle(ResolverStyle.STRICT)

fun insuranceDraftOf(policy: InsurancePolicy) = InsuranceDraft(
    policy.id, policy.kind, policy.insurer, policy.name, policy.insured.joinToString(", "),
    amountText(policy.monthlyPremium), false, policy.coverages, policy.renewsOn?.format(insuranceDateFormat).orEmpty(), policy.note,
)

sealed interface InsuranceResult {
    data class Ok(val policy: InsurancePolicy) : InsuranceResult
    data class Invalid(val field: InsuranceField) : InsuranceResult
}

/** Names split on commas, trimmed, empty ones dropped, repeats kept once (first wins). */
fun insuredNames(text: String): List<String> = text.split(',', '،').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

/** "1.3.2027" or "01.03.2027" (also with / or -); empty is no date; null when it is not a date. */
fun parseInsuranceDate(text: String): Result<LocalDate?> {
    val cleaned = text.trim().replace('/', '.').replace('-', '.')
    if (cleaned.isEmpty()) return Result.success(null)
    return try {
        Result.success(LocalDate.parse(cleaned, insuranceDateFormat))
    } catch (_: DateTimeParseException) {
        Result.failure(IllegalArgumentException("not a date"))
    }
}

/** A yearly premium is divided by 12 to agorot, HALF_UP. Saving stamps [today] as the check date. */
fun buildPolicy(draft: InsuranceDraft, today: LocalDate, newId: () -> String): InsuranceResult {
    if (draft.insurer.isBlank()) return InsuranceResult.Invalid(InsuranceField.INSURER)
    val names = insuredNames(draft.insured)
    if (names.isEmpty() || names.any { it.length > 40 } || names.size > 10) return InsuranceResult.Invalid(InsuranceField.INSURED)
    val amount = parseAmount(draft.premium) ?: return InsuranceResult.Invalid(InsuranceField.PREMIUM)
    val monthly = if (draft.yearly) Money(Math.floorDiv(amount.agorot + 6, 12)) else amount
    val renewsOn = parseInsuranceDate(draft.renewsOn).getOrElse { return InsuranceResult.Invalid(InsuranceField.RENEWS_ON) }
    return InsuranceResult.Ok(
        InsurancePolicy(
            draft.id ?: newId(), draft.kind, draft.insurer.trim().take(80), draft.name.trim().take(80), names, monthly,
            draft.coverages, renewsOn, today, draft.note.trim().take(500),
        )
    )
}
