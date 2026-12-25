package com.menash.myself.feature.money

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Read only: the rows come from the update file. This holds only whether the screen is open. */
data class InvestmentsUi(val open: Boolean = false)

class InvestmentsViewModel : ViewModel() {
    private val state = MutableStateFlow(InvestmentsUi())
    val ui: StateFlow<InvestmentsUi> = state.asStateFlow()

    fun open() { state.value = InvestmentsUi(open = true) }
    fun close() { state.value = InvestmentsUi(open = false) }

    companion object {
        val factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = InvestmentsViewModel() as T
        }
    }
}
