package com.menash.myself.feature.household

import com.menash.myself.core.data.repository.HouseholdRepositoryInterface
import com.menash.myself.core.data.session.DefaultErrorReporter
import com.menash.myself.core.domain.model.Household
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HouseholdViewModelTest {
    private class FakeRepository : HouseholdRepositoryInterface {
        val invited = mutableListOf<String>()
        var answer = CompletableDeferred<Unit>()
        override fun observeHousehold() = flowOf<Household?>(null)
        override suspend fun invitePartner(householdId: String, email: String) {
            invited += "$householdId $email"
            answer.await()
        }
    }

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun sent_isSaidOnlyAfterTheServerTookIt() {
        val repo = FakeRepository()
        val vm = HouseholdViewModel(repo, DefaultErrorReporter())
        vm.invitePartner("h", "daniel@example.com")
        vm.invitePartner("h", "daniel@example.com") // a second tap while sending does nothing
        vm.inviteSeen()
        assertEquals(InviteStatus.SENDING, vm.invite.value)
        repo.answer.complete(Unit)
        assertEquals(InviteStatus.SENT, vm.invite.value)
        assertEquals(listOf("h daniel@example.com"), repo.invited)
        vm.inviteSeen()
        assertEquals(InviteStatus.IDLE, vm.invite.value)
    }

    @Test
    fun aFailure_isSaid_andCanBeTriedAgain() {
        val repo = FakeRepository().apply { answer.completeExceptionally(IllegalStateException("offline")) }
        val vm = HouseholdViewModel(repo, DefaultErrorReporter())
        vm.invitePartner("h", "daniel@example.com")
        assertEquals(InviteStatus.FAILED, vm.invite.value)
        repo.answer = CompletableDeferred(Unit)
        vm.invitePartner("h", "daniel@example.com")
        assertEquals(InviteStatus.SENT, vm.invite.value)
    }
}
