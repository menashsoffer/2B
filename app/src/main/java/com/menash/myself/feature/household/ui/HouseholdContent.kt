package com.menash.myself.feature.household.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.menash.myself.R
import com.menash.myself.core.designsystem.component.AreaLabel
import com.menash.myself.core.designsystem.component.Chip
import com.menash.myself.core.designsystem.component.ChipVariant
import com.menash.myself.core.designsystem.component.DataCard
import com.menash.myself.core.designsystem.component.ErrorState
import com.menash.myself.core.designsystem.component.FloatingNavBarDefaults
import com.menash.myself.core.designsystem.component.GroupTitle
import com.menash.myself.core.designsystem.component.LoadingState
import com.menash.myself.core.designsystem.component.PrimaryButton
import com.menash.myself.core.designsystem.component.ProfileAvatar
import com.menash.myself.core.designsystem.component.ScreenHeader
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Spacing
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.feature.household.HouseholdPeople
import com.menash.myself.feature.household.InviteStatus
import com.menash.myself.feature.household.PartnerState
import com.menash.myself.feature.household.isInviteEmail

data class HouseholdUi(
    val myName: String?,
    val myEmail: String?,
    val people: HouseholdPeople?,
    val loadError: String? = null,
    val email: String = "",
    val invite: InviteStatus = InviteStatus.IDLE,
)

class HouseholdActions(val onBack: () -> Unit = {}, val onEmail: (String) -> Unit = {}, val onInvite: () -> Unit = {}, val onRetry: () -> Unit = {})

/** Who is in the home, what they see together, and one way to bring the other person in. */
@Composable
fun HouseholdContent(ui: HouseholdUi, actions: HouseholdActions, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.appColors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(FloatingNavBarDefaults.contentPadding())
            .padding(start = Spacing.s16, end = Spacing.s16, top = Spacing.s8)
            .testTag("household_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = actions.onBack, modifier = Modifier.testTag("household_back_button")) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.ui_str_180),
                    tint = MaterialTheme.appColors.textPrimary,
                )
            }
            ScreenHeader(title = stringResource(R.string.account_household))
        }
        val people = ui.people
        if (people == null) {
            when {
                ui.myEmail == null -> Text(
                    stringResource(R.string.household_guest), style = AppType.body, color = MaterialTheme.appColors.textSecondary,
                    modifier = Modifier.testTag("household_guest"),
                )
                ui.loadError != null -> ErrorState(message = ui.loadError, onRetry = actions.onRetry)
                else -> LoadingState(testTag = "household_loading")
            }
            return@Column
        }
        PeopleCard(ui, people)
        if (people.canInvite) InviteCard(ui, people, actions)
        GroupTitle(stringResource(R.string.household_sees))
        SeesCard()
    }
}

@Composable
private fun PeopleCard(ui: HouseholdUi, people: HouseholdPeople) {
    DataCard(Modifier.testTag("household_people")) {
        Text(
            stringResource(
                when (people.partner) {
                    PartnerState.CONNECTED -> R.string.household_two
                    PartnerState.INVITED -> R.string.household_waiting
                    PartnerState.NONE -> R.string.household_alone
                },
            ),
            style = AppType.title, color = MaterialTheme.appColors.textPrimary, modifier = Modifier.testTag("household_answer"),
        )
        val name = ui.myName?.takeIf { it.isNotBlank() }
        Person(name ?: stringResource(R.string.household_me), ui.myEmail, avatar = name)
        if (people.partner != PartnerState.NONE) {
            Person(stringResource(R.string.household_partner), people.partnerEmail, avatar = people.partnerEmail?.uppercase()) {
                val connected = people.partner == PartnerState.CONNECTED
                Chip(
                    text = stringResource(if (connected) R.string.household_connected else R.string.household_pending),
                    variant = if (connected) ChipVariant.Success else ChipVariant.Warning,
                    leadingIcon = if (connected) Icons.Outlined.CheckCircle else Icons.Outlined.HourglassTop,
                )
            }
        }
    }
}

@Composable
private fun Person(name: String, email: String?, avatar: String?, state: @Composable () -> Unit = {}) {
    val colors = MaterialTheme.appColors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ProfileAvatar(displayName = avatar, onClick = null)
        Column(Modifier.weight(1f)) {
            Text(name, style = AppType.body, color = colors.textPrimary)
            if (!email.isNullOrBlank()) Text(email, style = AppType.caption, color = colors.textSecondary)
        }
        state()
    }
}

@Composable
private fun InviteCard(ui: HouseholdUi, people: HouseholdPeople, actions: HouseholdActions) {
    val colors = MaterialTheme.appColors
    val again = people.partner == PartnerState.INVITED
    DataCard(Modifier.testTag("partner_invite_card")) {
        AreaLabel(Icons.Outlined.GroupAdd, stringResource(if (again) R.string.household_invite_again else R.string.household_invite), AreaTone.Teal)
        Text(stringResource(R.string.household_invite_detail), style = AppType.caption, color = colors.textSecondary)
        OutlinedTextField(
            value = ui.email,
            onValueChange = actions.onEmail,
            label = { Text(stringResource(R.string.household_email)) },
            singleLine = true,
            enabled = ui.invite != InviteStatus.SENDING,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth().testTag("partner_email_input"),
        )
        PrimaryButton(
            text = stringResource(R.string.household_send),
            onClick = actions.onInvite,
            enabled = isInviteEmail(ui.email),
            isLoading = ui.invite == InviteStatus.SENDING,
            icon = Icons.AutoMirrored.Outlined.Send,
            modifier = Modifier.fillMaxWidth().testTag("send_invite_button"),
        )
        when (ui.invite) {
            InviteStatus.SENT -> Text(stringResource(R.string.household_sent), style = AppType.caption, color = colors.success)
            InviteStatus.FAILED -> Text(stringResource(R.string.household_failed), style = AppType.caption, color = colors.danger)
            else -> Unit
        }
    }
}

@Composable
private fun SeesCard() {
    DataCard(Modifier.testTag("household_sees")) {
        Sees(Icons.Outlined.AccountBalanceWallet, AreaTone.Teal, R.string.household_shared, R.string.household_shared_detail)
        Sees(Icons.Outlined.Lock, AreaTone.Violet, R.string.household_private, R.string.household_private_detail)
    }
}

@Composable
private fun Sees(icon: ImageVector, tone: AreaTone, title: Int, detail: Int) {
    val colors = MaterialTheme.appColors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = tone.color, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = AppType.body, color = colors.textPrimary)
            Text(stringResource(detail), style = AppType.caption, color = colors.textSecondary)
        }
    }
}
