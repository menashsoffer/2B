package com.menash.myself.feature.household

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.menash.myself.core.data.repository.HouseholdRepositoryInterface
import com.menash.myself.core.data.session.ErrorReporter
import com.menash.myself.core.domain.model.Household
import com.menash.myself.core.ui.BaseViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn

class HouseholdViewModel(
    private val householdRepository: HouseholdRepositoryInterface,
    errorReporter: ErrorReporter
) : BaseViewModel(errorReporter) {

    val household: StateFlow<Household?> = householdRepository.observeMyHousehold()
        .catch { e -> if (e is Exception) handleException("observeHousehold", e) else throw e }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _invite = MutableStateFlow(InviteStatus.IDLE)
    val invite: StateFlow<InviteStatus> = _invite.asStateFlow()

    fun invitePartner(householdId: String, partnerEmail: String) {
        if (_invite.value == InviteStatus.SENDING) return
        _invite.value = InviteStatus.SENDING
        safeLaunch("invitePartner", onError = { _invite.value = InviteStatus.FAILED }) {
            householdRepository.invitePartner(householdId, partnerEmail)
            _invite.value = InviteStatus.SENT
        }
    }

    /** The address is being changed, so the last answer no longer speaks about it. */
    fun inviteSeen() {
        if (_invite.value != InviteStatus.SENDING) _invite.value = InviteStatus.IDLE
    }

    fun ensureHouseholdExists() {
        safeLaunch("ensureHouseholdExists") {
            householdRepository.ensureHouseholdExists()
        }
    }

    companion object {
        fun factory(
            householdRepository: HouseholdRepositoryInterface,
            errorReporter: ErrorReporter
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HouseholdViewModel(householdRepository, errorReporter) as T
                }
            }
    }
}
