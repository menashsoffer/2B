package com.menash.myself.feature.update.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.MoneyFormatter
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.di.LocalAppContainer
import com.menash.myself.feature.money.ui.SaveFailure
import com.menash.myself.feature.update.UpdatePlan
import com.menash.myself.feature.update.UpdateUi
import com.menash.myself.feature.update.UpdateViewModel

/** Over any tab: an update file from Claude waits here for a yes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateHost() {
    val container = LocalAppContainer.current
    val viewModel: UpdateViewModel = viewModel(
        factory = UpdateViewModel.factory(
            container.updateInbox, container.moneyRepository, container.hoursRepository, container.errorReporter, container.uiEvents,
        ),
    )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val shown = ui ?: return
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.appColors.card,
    ) { UpdateContent(shown, viewModel::apply, viewModel::dismiss) }
}

/** The sheet body; stateless so goldens render it without a window. */
@Composable
fun UpdateContent(ui: UpdateUi, onApply: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.appColors
    val plan = ui.plan
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = Spacing.s16)
            .padding(bottom = Spacing.s24)
            .testTag("update_sheet"),
        verticalArrangement = Arrangement.spacedBy(Spacing.s16),
    ) {
        Text(stringResource(R.string.update_title), style = AppType.title, color = colors.textPrimary)
        val message = when {
            ui.unreadable -> R.string.update_unreadable
            !ui.signedIn -> R.string.update_signed_out
            plan == null -> R.string.update_loading
            plan.isEmpty -> R.string.update_nothing
            else -> R.string.update_subtitle
        }
        Text(stringResource(message), style = AppType.body, color = colors.textSecondary)
        if (plan == null || plan.isEmpty || !ui.signedIn) {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("update_close")) { Text(stringResource(R.string.update_close)) }
            return@Column
        }
        PlanRows(plan)
        PrimaryButton(
            text = stringResource(R.string.update_apply), onClick = onApply, isLoading = ui.saving,
            modifier = Modifier.fillMaxWidth().testTag("update_apply"),
        )
        SaveFailure(ui.saveError, onApply)
        TextButton(onClick = onDismiss, enabled = !ui.saving, modifier = Modifier.testTag("update_close")) {
            Text(stringResource(R.string.update_later))
        }
    }
}

@Composable
private fun PlanRows(plan: UpdatePlan) {
    if (plan.charges.write.isNotEmpty()) PlanRow(
        R.string.update_charges,
        listOfNotNull(
            plan.charges.added.takeIf { it > 0 }?.let { stringResource(R.string.update_charges_new, it) },
            plan.charges.replaced.takeIf { it > 0 }?.let { stringResource(R.string.update_charges_replaced, it) },
            stringResource(R.string.update_total, MoneyFormatter.format(plan.chargesTotal, includeAgorot = true)),
        ),
    )
    if (plan.days.write.isNotEmpty()) PlanRow(
        R.string.update_days,
        listOfNotNull(
            plan.days.added.takeIf { it > 0 }?.let { stringResource(R.string.update_days_new, it) },
            plan.days.replaced.takeIf { it > 0 }?.let { stringResource(R.string.update_days_replaced, it) },
        ),
    )
    if (plan.settings != null) PlanRow(R.string.update_settings, listOf(stringResource(R.string.update_settings_changed)))
    if (!plan.investments.isEmpty) PlanRow(
        R.string.update_investments,
        listOfNotNull(
            plan.investments.rows.takeIf { it > 0 }?.let { stringResource(R.string.update_investments_rows, it) },
            plan.investments.replaced.takeIf { it > 0 }?.let { stringResource(R.string.update_charges_replaced, it) },
            plan.investments.quote?.let { stringResource(R.string.update_investments_quote, it.asOf.toString()) },
        ),
    )
    if (plan.policies.write.isNotEmpty()) PlanRow(
        R.string.update_policies,
        listOfNotNull(
            plan.policies.added.takeIf { it > 0 }?.let { stringResource(R.string.update_charges_new, it) },
            plan.policies.replaced.takeIf { it > 0 }?.let { stringResource(R.string.update_charges_replaced, it) },
        ),
    )
}

@Composable
private fun PlanRow(title: Int, details: List<String>) {
    val colors = MaterialTheme.appColors
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
        Text(stringResource(title), style = AppType.title, color = colors.textPrimary)
        Text(details.joinToString(" · "), style = AppType.body, color = colors.textSecondary)
    }
}
