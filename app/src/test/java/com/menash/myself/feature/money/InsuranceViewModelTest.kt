package com.menash.myself.feature.money

import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.data.MoneyCollection
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.domain.InsuranceKind
import com.menash.myself.feature.money.domain.InsurancePolicy
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InsuranceViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val today = LocalDate.of(2026, 12, 25)
    private val policy = InsurancePolicy("i", InsuranceKind.HEALTH, "הראל", "", listOf("דנה"), Money(10_000), emptySet(), null, today)

    @Test fun savingNewPolicyStoresItAndClosesEditor() {
        val repo = FakeMoneyRepository()
        val vm = InsuranceViewModel(repo, { today }, DefaultErrorReporter())
        vm.open()
        vm.startAdding()
        vm.update { it.copy(insurer = "כללית", insured = "יואב", premium = "120") }
        vm.save()
        val saved = repo.saved.single() as MoneyEntry.InsurancePolicyEntry
        assertEquals("כללית", saved.value.insurer)
        assertEquals(Money(12_000), saved.value.monthlyPremium)
        assertNull(vm.ui.value.editor)
        assertTrue(vm.ui.value.open)
    }

    @Test fun invalidDraftKeepsEditorWithField() {
        val vm = InsuranceViewModel(FakeMoneyRepository(), { today }, DefaultErrorReporter())
        vm.startAdding()
        vm.save()
        assertEquals(InsuranceField.INSURER, vm.ui.value.editor?.invalid)
    }

    @Test fun deletingExistingPolicyCallsRepositoryAndClosesEditor() {
        val repo = FakeMoneyRepository(MoneySamples.filled.copy(insurancePolicies = listOf(policy)))
        val vm = InsuranceViewModel(repo, { today }, DefaultErrorReporter())
        vm.edit(policy)
        vm.requestDelete(true)
        vm.delete()
        assertEquals(listOf(MoneyCollection.INSURANCE_POLICIES to "i"), repo.deleted)
        assertNull(vm.ui.value.editor)
    }
}
