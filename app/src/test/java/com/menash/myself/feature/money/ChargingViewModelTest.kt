package com.menash.myself.feature.money

import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.data.MoneyCollection
import com.menash.myself.feature.money.data.MoneyDocuments
import com.menash.myself.feature.money.data.MoneyEntry
import com.menash.myself.feature.money.data.MoneyRepository
import com.menash.myself.feature.money.domain.ChargeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ChargingViewModelTest {
    private val today = LocalDate.of(2026, 12, 25)
    private val withCharges = MoneySamples.filled.copy(charges = MoneySamples.charges)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(repo: MoneyRepository) =
        ChargingViewModel(repo, { today }, DefaultErrorReporter(), newId = { "charge-new" }, now = { 99 })

    @Test
    fun aNewCharge_showsItsCostWhileTyping_andIsSaved() {
        val repo = FakeMoneyRepository(withCharges)
        val vm = viewModel(repo)
        vm.open()
        vm.start()
        assertEquals(today, vm.ui.value.editor!!.draft.date)
        assertFalse(vm.ui.value.editor!!.dirty)
        vm.save()
        assertTrue(vm.ui.value.editor!!.invalid)
        vm.update { it.copy(price = "1.2", kwh = "50", parking = "10", place = " חניון לדוגמה ") }
        assertFalse(vm.ui.value.editor!!.invalid)
        assertTrue(vm.ui.value.editor!!.dirty)
        assertEquals(Money(7_000), vm.ui.value.editor!!.preview)
        vm.save()
        assertNull(vm.ui.value.editor)
        val saved = (repo.saved.single() as MoneyEntry.ChargeEntry).value
        assertEquals("charge-new", saved.id)
        assertEquals(99L, saved.order)
        assertEquals("חניון לדוגמה", saved.place)
        assertEquals(ChargeSource.APP, saved.source)
    }

    @Test
    fun anUndatedCharge_staysUndatedInItsYear_untilADateIsPicked() {
        val repo = FakeMoneyRepository(withCharges)
        val vm = viewModel(repo)
        vm.edit(MoneySamples.charges[3])
        vm.update { it.copy(price = "0.55") }
        vm.save()
        val saved = (repo.saved.single() as MoneyEntry.ChargeEntry).value
        assertNull(saved.date)
        assertEquals(2026, saved.year)
        assertEquals(7L, saved.order)
        vm.edit(MoneySamples.charges[3])
        vm.update { it.copy(date = LocalDate.of(2025, 5, 1)) }
        vm.save()
        assertEquals(2025, (repo.saved.last() as MoneyEntry.ChargeEntry).value.year)
    }

    @Test
    fun years_canBeSwitched_andCloseStartsOver() {
        val vm = viewModel(FakeMoneyRepository(withCharges))
        vm.open()
        assertEquals(2026, vm.ui.value.shown!!.year)
        vm.showYear(2025)
        assertEquals(2025, vm.ui.value.shown!!.year)
        vm.close()
        assertFalse(vm.ui.value.open)
        assertEquals(2026, vm.ui.value.shown!!.year)
    }

    @Test
    fun delete_asksFirst_andANewChargeHasNothingToDelete() {
        val repo = FakeMoneyRepository(withCharges)
        val vm = viewModel(repo)
        vm.start()
        vm.delete()
        assertNotNull(vm.ui.value.editor)
        vm.dismiss()
        assertNull(vm.ui.value.editor)
        vm.edit(MoneySamples.charges[0])
        vm.requestDelete(true)
        assertTrue(vm.ui.value.editor!!.confirmDelete)
        vm.delete()
        assertEquals(listOf(MoneyCollection.CHARGES to "charge-1"), repo.deleted)
    }

    @Test
    fun whileSaving_nothingElseHappens_andAFailureKeepsTheForm() {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeMoneyRepository(withCharges)
        val vm = viewModel(object : MoneyRepository by repo {
            override suspend fun save(entry: MoneyEntry) = gate.await()
        })
        vm.edit(MoneySamples.charges[0])
        vm.save()
        assertTrue(vm.ui.value.editor!!.saving)
        vm.save(); vm.dismiss(); vm.close(); vm.delete(); vm.requestDelete(true); vm.update { it.copy(kwh = "1") }
        assertFalse(vm.ui.value.editor!!.confirmDelete)
        assertEquals("40.125", vm.ui.value.editor!!.draft.kwh)
        gate.completeExceptionally(IllegalStateException("refused"))
        assertFalse(vm.ui.value.editor!!.saving)
        assertNotNull(vm.ui.value.editor!!.saveError)
    }

    @Test
    fun unreadableNumbers_areNotACharge() {
        fun draft(price: String = "1", kwh: String = "1", parking: String = "") =
            buildCharge(ChargeDraft(year = 2026, date = today, price = price, kwh = kwh, parking = parking), { "x" }, { 1 })
        assertNotNull(draft())
        assertNotNull(draft(price = "₪0"))
        assertNull(draft(price = ""))
        assertNull(draft(price = "-1"))
        assertNull(draft(kwh = "0"))
        assertNull(draft(kwh = "10000"))
        assertNull(draft(kwh = "abc"))
        assertNull(draft(parking = "abc"))
        assertEquals("0.123457", draft(price = "0.12345678")!!.pricePerKwh.toPlainString())
    }

    @Test
    fun places_areTheLastOnes_withTheirLastPrice() {
        assertEquals(listOf(ChargePlace("חניון לדוגמה", "1.05"), ChargePlace("בית", "0")), recentPlaces(MoneySamples.charges))
    }

    @Test
    fun documents_roundTrip() {
        MoneySamples.charges.forEach { charge ->
            val entry = MoneyEntry.ChargeEntry(charge)
            assertEquals(entry, MoneyDocuments.decode(MoneyCollection.CHARGES, charge.id, MoneyDocuments.encode(entry)))
        }
    }
}
