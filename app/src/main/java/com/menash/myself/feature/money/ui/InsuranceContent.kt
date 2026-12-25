package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.KnowCard
import com.menash.myself.core.designsystem.component.MoneyFigure
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.RankedBar
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.money.InsuranceUi
import com.menash.myself.feature.money.domain.InsurancePolicy
import com.menash.myself.feature.money.domain.InsuranceSnapshot
import com.menash.myself.feature.money.domain.coverageMatrix
import com.menash.myself.feature.money.insuranceDateFormat

data class InsuranceActions(
    val onAdd: () -> Unit = {},
    val onPolicy: (InsurancePolicy) -> Unit = {},
    val onClose: () -> Unit = {},
)

/** "ביטוחים" full screen: what it costs, who is covered for what, what renews next, and the policies. */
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MoneySubScreen(title = stringResource(R.string.insurance_title), onBack = actions.onClose)
        val snapshot = ui.view.snapshot
        if (snapshot == null) {
            DataCard(Modifier.testTag("insurance_empty")) {
                Text(stringResource(R.string.insurance_empty_title), style = AppType.title, color = MaterialTheme.appColors.textPrimary)
                Quiet(stringResource(R.string.insurance_empty_detail))
            }
            PrimaryButton(
                text = stringResource(R.string.insurance_add), onClick = actions.onAdd, icon = Icons.Outlined.Add,
                modifier = Modifier.fillMaxWidth().testTag("insurance_add_first"),
            )
            return@Column
        }
        Totals(snapshot)
        Overlaps(snapshot, ui.view.policies)
        CoverageTable(coverageMatrix(ui.view.policies))
        Renewals(snapshot, actions)
        Policies(ui.view.policies, snapshot, actions)
    }
}

/** The monthly cost, the yearly one, and what each person's policies cost. */
@Composable
private fun Totals(snapshot: InsuranceSnapshot) {
    DataCard(Modifier.testTag("insurance_totals")) {
        Quiet(stringResource(R.string.insurance_monthly))
        MoneyFigure(snapshot.monthly)
        Quiet(stringResource(R.string.insurance_yearly, formatMoney(snapshot.yearly)))
        if (snapshot.byPerson.size > 1) {
            val most = snapshot.byPerson.maxOf { it.monthly.agorot }.coerceAtLeast(1L).toFloat()
            snapshot.byPerson.forEach { person ->
                RankedBar(person.person, formatMoney(person.monthly), person.monthly.agorot / most, color = AreaTone.Pink.color)
            }
            Quiet(stringResource(R.string.insurance_by_person_note))
        }
    }
}

/** Paying twice for the same cover is the one thing here worth acting on. */
@Composable
private fun Overlaps(snapshot: InsuranceSnapshot, policies: List<InsurancePolicy>) {
    if (snapshot.overlaps.isEmpty()) return
    val byId = policies.associateBy { it.id }
    var open by rememberSaveable { mutableStateOf(false) }
    KnowCard(
        pluralStringResource(R.plurals.insurance_overlaps, snapshot.overlaps.size, snapshot.overlaps.size), Modifier.testTag("insurance_overlaps"),
        detail = stringResource(R.string.insurance_overlaps_detail), icon = Icons.Outlined.ContentCopy, onClick = { open = !open },
    )
    if (open) MoneySurface(testTag = "insurance_overlap_rows") {
        snapshot.overlaps.forEach { overlap ->
            AmountRow(
                title = stringResource(R.string.insurance_overlap_row, overlap.person, coverageLabel(overlap.coverage)),
                detail = stringResource(
                    R.string.insurance_overlap_detail, overlap.policyIds.size,
                    overlap.policyIds.mapNotNull { byId[it]?.insurer }.joinToString(", "),
                ),
                amount = null,
            )
        }
    }
}

@Composable
private fun Renewals(snapshot: InsuranceSnapshot, actions: InsuranceActions) {
    if (snapshot.renewingSoon.isEmpty() && snapshot.pastRenewal.isEmpty()) return
    GroupTitle(stringResource(R.string.insurance_renewals))
    MoneySurface(testTag = "insurance_renewals") {
        (snapshot.pastRenewal.map { it to true } + snapshot.renewingSoon.map { it to false }).forEach { (policy, past) ->
            AmountRow(
                title = "${insuranceKindLabel(policy.kind)} · ${policy.insurer}",
                detail = stringResource(if (past) R.string.insurance_past_renewal else R.string.insurance_renews_on, policy.renewsOn!!.format(insuranceDateFormat)),
                detailColor = if (past) MaterialTheme.appColors.warning else null,
                amount = formatMoney(policy.monthlyPremium),
                leadingIcon = Icons.Outlined.EventRepeat,
                action = RowAction.Edit { actions.onPolicy(policy) },
            )
        }
    }
}

@Composable
private fun Policies(policies: List<InsurancePolicy>, snapshot: InsuranceSnapshot, actions: InsuranceActions) {
    GroupTitle(
        stringResource(R.string.insurance_policies), actionIcon = Icons.Outlined.Add, actionLabel = stringResource(R.string.insurance_add),
        actionTag = "insurance_add", onAction = actions.onAdd,
    )
    val stale = snapshot.stale.map { it.id }.toSet()
    MoneySurface(testTag = "insurance_policies") {
        policies.forEach { policy ->
            val who = policy.insured.joinToString(", ")
            AmountRow(
                title = listOf(insuranceKindLabel(policy.kind), policy.insurer).filter { it.isNotBlank() }.joinToString(" · "),
                detail = listOf(policy.name, who, if (policy.id in stale) stringResource(R.string.insurance_stale) else "").filter { it.isNotBlank() }.joinToString(" · "),
                amount = formatMoney(policy.monthlyPremium),
                leadingIcon = insuranceKindIcon(policy.kind),
                action = RowAction.Edit { actions.onPolicy(policy) },
                testTag = "insurance_policy_${policy.id}",
            )
        }
    }
}
