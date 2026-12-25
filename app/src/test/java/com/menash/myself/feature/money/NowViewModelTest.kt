package com.menash.myself.feature.money

import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.domain.BankAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class NowViewModelTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val account = BankAccount(
        id = "account-1", name = "עו״ש לדוגמה", balance = Money(-250_000), asOf = LocalDate.of(2026, 12, 20),
        creditLine = Money(1_000_000), overdraftRatePercent = BigDecimal("9.5"),
    )

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(repo: MoneyRepository) = NowViewModel(repo, { today }, DefaultErrorReporter(), newId = { "account-new" })

    @Test
    fun aNewAccount_inOverdraft_isSavedNegative_withTodayAsItsDate() {
        val repo = FakeMoneyRepository(MoneySamples.filled)
        val vm = viewModel(repo)
        vm.open()
        vm.start()
        vm.save()
        assertEquals(BankAccountField.NAME, vm.ui.value.editor!!.invalid)
        vm.update { it.copy(name = " עו״ש ", balance = "1,250.50", overdraft = true, creditLine = "5000", overdraftRate = "11.25%") }
        assertNull(vm.ui.value.editor!!.invalid)
        assertTrue(vm.ui.value.editor!!.dirty)
        vm.save()
        assertNull(vm.ui.value.editor)
        val saved = (repo.saved.single() as MoneyEntry.BankAccountEntry).value
        assertEquals("account-new", saved.id)
        assertEquals("עו״ש", saved.name)
        assertEquals(Money(-125_050), saved.balance)
        assertEquals(Money(500_000), saved.creditLine)
        assertEquals(BigDecimal("11.25"), saved.overdraftRatePercent)
        assertEquals(BigDecimal.ZERO, saved.creditRatePercent)
        assertEquals(today, saved.asOf)
    }

    @Test
    fun editing_keepsTheId_andStampsToday() {
        val repo = FakeMoneyRepository(MoneySamples.filled)
        val vm = viewModel(repo)
        vm.edit(account)
        val draft = vm.ui.value.editor!!.draft
        assertEquals("2500", draft.balance)
        assertTrue(draft.overdraft)
        assertEquals("9.5", draft.overdraftRate)
        assertEquals("", draft.creditRate)
        vm.update { it.copy(balance = "100", overdraft = false) }
        vm.save()
        val saved = (repo.saved.single() as MoneyEntry.BankAccountEntry).value
        assertEquals("account-1", saved.id)
        assertEquals(Money(10_000), saved.balance)
        assertEquals(today, saved.asOf)
    }

    @Test
    fun badNumbers_markTheirField() {
        val vm = viewModel(FakeMoneyRepository(MoneySamples.filled))
        vm.start()
        vm.update { it.copy(name = "א", balance = "abc") }
        vm.save()
        assertEquals(BankAccountField.BALANCE, vm.ui.value.editor!!.invalid)
        vm.update { it.copy(balance = "10", creditLine = "-5") }
        vm.save()
        assertEquals(BankAccountField.CREDIT_LINE, vm.ui.value.editor!!.invalid)
        vm.update { it.copy(creditLine = "", overdraftRate = "101") }
        vm.save()
        assertEquals(BankAccountField.OVERDRAFT_RATE, vm.ui.value.editor!!.invalid)
        vm.update { it.copy(overdraftRate = "", creditRate = "x") }
        vm.save()
        assertEquals(BankAccountField.CREDIT_RATE, vm.ui.value.editor!!.invalid)
    }

    @Test
    fun close_clearsTheSheet_andDeleteNeedsAStoredAccount() {
        val vm = viewModel(FakeMoneyRepository(MoneySamples.filled))
        vm.open()
        vm.start()
        vm.delete()
        assertTrue(vm.ui.value.editor != null)
        vm.close()
        assertFalse(vm.ui.value.open)
        assertNull(vm.ui.value.editor)
    }
}
