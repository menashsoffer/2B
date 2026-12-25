package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.InsuranceUi
import com.menash.myself.feature.money.insuranceDateFormat
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.InsuranceSnapshot

data class InsuranceActions(
    val onAdd: () -> Unit = {},
    val onPolicy: (InsurancePolicy) -> Unit = {},
    val onClose: () -> Unit = {},
)

/** "ביטוחים" full screen: cost, duplicate cover, renewals, cost per person, then every policy by kind. */
@Composable
fun InsuranceContent(ui: InsuranceUi, actions: InsuranceActions, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(FloatingNavBarDefaults.contentPadding())
            .padding(start = Spacing.s16, end = Spacing.s16, top = Spacing.s8)
            .testTag("insurance_content"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        MoneySubScreen(title = stringResource(R.string.insurance_title), subtitle = stringResource(R.string.insurance_subtitle), onBack = actions.onClose)
        val snapshot = ui.view.snapshot
        if (snapshot == null) {
            MoneySurface(testTag = "insurance_empty") {
                Column(Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s8), verticalArrangement = Arrangement.spacedBy(Spacing.s8)) {
                    Text(stringResource(R.string.insurance_empty_title), style = AppType.title, color = MaterialTheme.appColors.textPrimary)
                    Text(stringResource(R.string.insurance_empty_detail), style = AppType.body, color = MaterialTheme.appColors.textSecondary)
                }
            }
            PrimaryButton(text = stringResource(R.string.insurance_add), onClick = actions.onAdd, modifier = Modifier.fillMaxWidth().testTag("insurance_add_first"))
            return@Column
        }
        Totals(snapshot)
        Overlaps(snapshot, ui.view.policies)
        Renewals(snapshot, actions)
        ByPerson(snapshot)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.insurance_policies), modifier = Modifier.weight(1f))
            TextButton(onClick = actions.onAdd, modifier = Modifier.testTag("insurance_add")) {
                Text(stringResource(R.string.insurance_add), style = AppType.caption)
            }
        }
        val stale = snapshot.stale.map { it.id }.toSet()
        MoneySurface(testTag = "insurance_policies") {
            ui.view.policies.forEach { policy ->
                val checked = stringResource(R.string.insurance_policy_detail, policy.insured.joinToString(", "), policy.lastUpdated.format(insuranceDateFormat))
                AmountRow(
                    title = listOf(insuranceKindLabel(policy.kind), policy.insurer, policy.name).filter { it.isNotBlank() }.joinToString(" · "),
                    detail = if (policy.id in stale) "$checked · ${stringResource(R.string.insurance_stale)}" else checked,
                    amount = formatMoney(policy.monthlyPremium),
                    action = RowAction.Edit { actions.onPolicy(policy) },
                    testTag = "insurance_policy_${policy.id}",
                )
            }
        }
    }
}

@Composable
private fun Totals(snapshot: InsuranceSnapshot) {
    MoneySurface(testTag = "insurance_totals") {
        Column(Modifier.padding(horizontal = Spacing.s16, vertical = Spacing.s8)) {
            Text(stringResource(R.string.insurance_monthly), style = AppType.caption, color = MaterialTheme.appColors.textSecondary)
            Text(formatMoney(snapshot.monthly), style = AppType.number, color = MaterialTheme.appColors.textPrimary)
        }
        AmountRow(title = stringResource(R.string.insurance_yearly), amount = formatMoney(snapshot.yearly))
    }
}

@Composable
private fun Overlaps(snapshot: InsuranceSnapshot, policies: List<InsurancePolicy>) {
    if (snapshot.overlaps.isEmpty()) return
    val byId = policies.associateBy { it.id }
    SectionTitle(stringResource(R.string.insurance_overlaps))
    MoneySurface(testTag = "insurance_overlaps") {
        snapshot.overlaps.forEach { overlap ->
            AmountRow(
                title = stringResource(R.string.insurance_overlap_row, overlap.person, coverageLabel(overlap.coverage)),
                detail = stringResource(
                    R.string.insurance_overlap_detail, overlap.policyIds.size,
                    overlap.policyIds.mapNotNull { byId[it]?.insurer }.joinToString(", "),
                ),
                amount = null,
                amountColor = MaterialTheme.appColors.danger,
            )
        }
    }
}

@Composable
private fun Renewals(snapshot: InsuranceSnapshot, actions: InsuranceActions) {
    if (snapshot.renewingSoon.isEmpty() && snapshot.pastRenewal.isEmpty()) return
    SectionTitle(stringResource(R.string.insurance_renewals))
    MoneySurface(testTag = "insurance_renewals") {
        snapshot.pastRenewal.forEach { policy ->
            AmountRow(
                title = "${insuranceKindLabel(policy.kind)} · ${policy.insurer}",
                detail = stringResource(R.string.insurance_past_renewal, policy.renewsOn!!.format(insuranceDateFormat)),
                amount = formatMoney(policy.monthlyPremium),
                amountColor = MaterialTheme.appColors.danger,
                action = RowAction.Edit { actions.onPolicy(policy) },
            )
        }
        snapshot.renewingSoon.forEach { policy ->
            AmountRow(
                title = "${insuranceKindLabel(policy.kind)} · ${policy.insurer}",
                detail = stringResource(R.string.insurance_renews_on, policy.renewsOn!!.format(insuranceDateFormat)),
                amount = formatMoney(policy.monthlyPremium),
                action = RowAction.Edit { actions.onPolicy(policy) },
            )
        }
    }
}

@Composable
private fun ByPerson(snapshot: InsuranceSnapshot) {
    if (snapshot.byPerson.size < 2) return
    SectionTitle(stringResource(R.string.insurance_by_person))
    MoneySurface(testTag = "insurance_by_person") {
        snapshot.byPerson.forEach { person ->
            AmountRow(
                title = person.person,
                detail = stringResource(R.string.insurance_person_detail, person.policyIds.size),
                amount = formatMoney(person.monthly),
            )
        }
        Text(
            stringResource(R.string.insurance_by_person_note),
            style = AppType.caption,
            color = MaterialTheme.appColors.textSecondary,
            modifier = Modifier.padding(horizontal = Spacing.s16).padding(bottom = Spacing.s8),
        )
    }
}
