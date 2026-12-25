package com.menash.myself.feature.account.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import com.menash.myself.feature.account.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import com.menash.myself.R
import com.menash.myself.core.data.account.DeletionStep
import com.menash.myself.core.designsystem.component.ListRow
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.ScreenHeader
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors

@Composable
fun AccountManagementContent(
    state: AccountManagementState,
    onAction: (AccountAction) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    onType: (String) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onSignIn: () -> Unit,
) {
    val colors = MaterialTheme.appColors
    val partner = state.household?.otherName(state.uid)?.takeIf { it.isNotBlank() } ?: stringResource(R.string.account_other_member)
    Surface(color = colors.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(Spacing.s16),
            verticalArrangement = Arrangement.spacedBy(Spacing.s16)) {
            // A failed operation remains resumable; dismissing must not restore household creation mid-account-delete.
            val closable = !state.busy && state.phase !in listOf(AccountPhase.DELETED, AccountPhase.COMPLETE)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (closable) IconButton(onClick = onClose, modifier = Modifier.testTag("account_close")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.account_close), tint = colors.textPrimary)
                }
                ScreenHeader(title = stringResource(R.string.account_management))
            }
            when (state.phase) {
                AccountPhase.LOADING, AccountPhase.RUNNING -> {
                    Text(stringResource(stepString(state.step ?: DeletionStep.NETWORK)), style = AppType.body)
                    Text(stringResource(R.string.account_keep_open), style = AppType.caption)
                    PrimaryButton(stringResource(R.string.account_in_progress), {}, isLoading = true)
                }
                AccountPhase.FAILED -> {
                    Text(stringResource(R.string.account_step_failed, stringResource(stepString(state.step ?: DeletionStep.NETWORK))), color = colors.danger)
                    if (state.step == DeletionStep.NETWORK) Text(stringResource(R.string.account_offline))
                    PrimaryButton(stringResource(R.string.account_retry), onRetry)
                }
                AccountPhase.DELETED -> {
                    Text(stringResource(R.string.account_deleted), style = AppType.title)
                    PrimaryButton(stringResource(R.string.account_back_signin), onSignIn)
                }
                AccountPhase.COMPLETE -> {
                    Text(stringResource(R.string.account_operation_complete), style = AppType.body)
                    PrimaryButton(stringResource(R.string.account_close), onClose)
                }
                else -> {
                    if (state.pendingAccount) Text(stringResource(R.string.account_resume))
                    if (state.household?.deleting == true) Text(stringResource(R.string.account_home_resume))
                    ActionRows(state, partner, onAction)
                }
            }
        }
    }
    AccountConfirmationDialogs(state, partner, onType, onConfirm, onCancel)
}

@Composable
private fun AccountConfirmationDialogs(
    state: AccountManagementState, partner: String, onType: (String) -> Unit,
    onConfirm: () -> Unit, onCancel: () -> Unit,
) {
    when (state.phase) {
        AccountPhase.TYPE_CONFIRM -> TypedDeletionDialog(state.typed, onType, onConfirm, onCancel)
        AccountPhase.CONFIRM, AccountPhase.SECOND_CONFIRM -> {
            val explanation = when {
                state.phase == AccountPhase.SECOND_CONFIRM -> stringResource(R.string.account_delete_household_partner, partner)
                state.action == AccountAction.LEAVE -> stringResource(R.string.account_leave_explanation, partner)
                state.action == AccountAction.TRANSFER -> stringResource(R.string.account_transfer_explanation, partner)
                state.household == null -> stringResource(R.string.account_delete_personal)
                !state.owner -> stringResource(R.string.account_delete_member, partner)
                state.other != null -> stringResource(R.string.account_delete_owner_partner, partner)
                else -> stringResource(R.string.account_delete_owner_alone)
            }
            AlertDialog(onDismissRequest = onCancel,
                title = { Text(stringResource(R.string.account_confirm_title)) }, text = { Text(explanation) },
                confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.account_confirm)) } },
                dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.account_cancel)) } })
        }
        else -> Unit
    }
}

/** What can be changed comes first; what cannot be undone sits apart from it, in red. */
@Composable
private fun ActionRows(state: AccountManagementState, partner: String, onAction: (AccountAction) -> Unit) {
    val home = state.household?.takeIf { !state.pendingAccount }
    if (home != null && !home.deleting && state.owner && state.other != null) ActionGroup {
        ActionRow(stringResource(R.string.account_transfer, partner), Icons.Outlined.SwapHoriz, danger = false) { onAction(AccountAction.TRANSFER) }
    }
    ActionGroup {
        if (home != null && !home.deleting && !state.owner) ActionRow(stringResource(R.string.account_leave), Icons.AutoMirrored.Outlined.Logout) { onAction(AccountAction.LEAVE) }
        if (home != null && state.owner) ActionRow(stringResource(R.string.account_delete_household), Icons.Outlined.DeleteOutline) { onAction(AccountAction.DELETE_HOUSEHOLD) }
        ActionRow(stringResource(R.string.account_delete), Icons.Outlined.PersonRemove) { onAction(AccountAction.DELETE_ACCOUNT) }
    }
}

@Composable
private fun ActionGroup(rows: @Composable () -> Unit) {
    Surface(color = MaterialTheme.appColors.card, shape = AppShapes.card, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = Spacing.s4)) { rows() }
    }
}

@Composable
private fun ActionRow(label: String, icon: ImageVector, danger: Boolean = true, onClick: () -> Unit) {
    val color = if (danger) MaterialTheme.appColors.danger else null
    ListRow(
        title = label, titleColor = color, onClick = onClick,
        leadingContent = { Icon(icon, contentDescription = null, tint = color ?: MaterialTheme.appColors.accent) },
    )
}

@Composable
fun TypedDeletionDialog(typed: String, onType: (String) -> Unit, onConfirm: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(onDismissRequest = onCancel, modifier = Modifier.testTag("account_typed_confirmation"),
        title = { Text(stringResource(R.string.account_delete_household)) },
        text = { TypedDeletionBody(typed, onType) },
        confirmButton = { PrimaryButton(stringResource(R.string.account_delete_household), onConfirm, enabled = typed == stringResource(R.string.account_delete_word)) },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.account_cancel)) } })
}

/** The dialog's body on its own, so a screenshot test can render it without a window. */
@Composable
fun TypedDeletionBody(typed: String, onType: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.s16)) {
        Text(stringResource(R.string.account_type_explanation))
        OutlinedTextField(value = typed, onValueChange = onType, singleLine = true,
            label = { Text(stringResource(R.string.account_delete_word)) })
    }
}

internal fun stepString(step: DeletionStep): Int = when (step) {
    DeletionStep.NETWORK -> R.string.account_step_network
    DeletionStep.REAUTHENTICATE -> R.string.account_step_reauth
    DeletionStep.HOUSEHOLD -> R.string.account_step_household
    DeletionStep.HOUSEHOLD_DATA -> R.string.account_step_household_data
    DeletionStep.INVITES -> R.string.account_step_invites
    DeletionStep.HOUSEHOLD_DOCUMENT -> R.string.account_step_household_document
    DeletionStep.PERSONAL_DATA -> R.string.account_step_personal
    DeletionStep.REPORTS -> R.string.account_step_reports
    DeletionStep.AUTH_ACCOUNT -> R.string.account_step_auth
    DeletionStep.SIGN_OUT -> R.string.account_step_signout
}
