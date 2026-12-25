package com.menash.myself.feature.household.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.menash.myself.core.di.LocalAppContainer
import com.menash.myself.feature.household.HouseholdViewModel
import com.menash.myself.feature.household.householdPeople

@Composable
fun HouseholdScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val viewModel: HouseholdViewModel = viewModel(factory = HouseholdViewModel.factory(container.householdRepository, container.errorReporter))
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val household by viewModel.household.collectAsStateWithLifecycle()
    val error by viewModel.errorState.collectAsStateWithLifecycle()
    val invite by viewModel.invite.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    HouseholdContent(
        HouseholdUi(user?.displayName, user?.email, household?.let { householdPeople(it, user?.uid.orEmpty()) }, error, email, invite),
        HouseholdActions(
            onBack = onBack,
            onEmail = { email = it; viewModel.inviteSeen() },
            onRetry = viewModel::clearError,
            onInvite = { household?.let { viewModel.invitePartner(it.id, email.trim()) } },
        ),
    )
}
