package com.menash.myself.feature.money.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Accessible
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Elderly
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.feature.money.domain.Coverage
import com.menash.myself.feature.money.domain.InsuranceKind

@Composable
internal fun insuranceKindLabel(kind: InsuranceKind): String = stringResource(
    when (kind) {
        InsuranceKind.HEALTH -> R.string.insurance_kind_health
        InsuranceKind.SUPPLEMENTARY -> R.string.insurance_kind_supplementary
        InsuranceKind.LIFE -> R.string.insurance_kind_life
        InsuranceKind.LONG_TERM_CARE -> R.string.insurance_kind_long_term_care
        InsuranceKind.CRITICAL_ILLNESS -> R.string.insurance_kind_critical_illness
        InsuranceKind.DISABILITY -> R.string.insurance_kind_disability
        InsuranceKind.DENTAL -> R.string.insurance_kind_dental
        InsuranceKind.CAR_MANDATORY -> R.string.insurance_kind_car_mandatory
        InsuranceKind.CAR_COMPREHENSIVE -> R.string.insurance_kind_car_comprehensive
        InsuranceKind.HOME_STRUCTURE -> R.string.insurance_kind_home_structure
        InsuranceKind.HOME_CONTENTS -> R.string.insurance_kind_home_contents
        InsuranceKind.MORTGAGE_LIFE -> R.string.insurance_kind_mortgage_life
        InsuranceKind.TRAVEL -> R.string.insurance_kind_travel
        InsuranceKind.OTHER -> R.string.insurance_kind_other
    }
)

@Composable
internal fun coverageLabel(coverage: Coverage): String = stringResource(
    when (coverage) {
        Coverage.SURGERY_ISRAEL -> R.string.insurance_cov_surgery_israel
        Coverage.SURGERY_ABROAD -> R.string.insurance_cov_surgery_abroad
        Coverage.TRANSPLANTS -> R.string.insurance_cov_transplants
        Coverage.DRUGS_OUTSIDE_BASKET -> R.string.insurance_cov_drugs
        Coverage.SPECIALISTS -> R.string.insurance_cov_specialists
        Coverage.TESTS -> R.string.insurance_cov_tests
        Coverage.ALTERNATIVE_MEDICINE -> R.string.insurance_cov_alternative
        Coverage.DENTAL -> R.string.insurance_cov_dental
        Coverage.CRITICAL_ILLNESS -> R.string.insurance_cov_critical_illness
        Coverage.LONG_TERM_CARE -> R.string.insurance_cov_long_term_care
        Coverage.DEATH -> R.string.insurance_cov_death
        Coverage.DISABILITY -> R.string.insurance_cov_disability
        Coverage.CAR_THIRD_PARTY -> R.string.insurance_cov_car_third_party
        Coverage.CAR_DAMAGE -> R.string.insurance_cov_car_damage
        Coverage.HOME -> R.string.insurance_cov_home
        Coverage.TRAVEL_MEDICAL -> R.string.insurance_cov_travel_medical
    }
)

/** One picture per kind of policy, so the list is scanned by shape. */
internal fun insuranceKindIcon(kind: InsuranceKind): ImageVector = when (kind) {
    InsuranceKind.HEALTH, InsuranceKind.SUPPLEMENTARY -> Icons.Outlined.MedicalServices
    InsuranceKind.LIFE, InsuranceKind.MORTGAGE_LIFE -> Icons.Outlined.FavoriteBorder
    InsuranceKind.LONG_TERM_CARE -> Icons.Outlined.Elderly
    InsuranceKind.CRITICAL_ILLNESS -> Icons.Outlined.MonitorHeart
    InsuranceKind.DISABILITY -> Icons.Outlined.Accessible
    InsuranceKind.DENTAL -> Icons.Outlined.MedicalServices
    InsuranceKind.CAR_MANDATORY, InsuranceKind.CAR_COMPREHENSIVE -> Icons.Outlined.DirectionsCar
    InsuranceKind.HOME_STRUCTURE, InsuranceKind.HOME_CONTENTS -> Icons.Outlined.Home
    InsuranceKind.TRAVEL -> Icons.Outlined.Flight
    InsuranceKind.OTHER -> Icons.Outlined.HealthAndSafety
}
