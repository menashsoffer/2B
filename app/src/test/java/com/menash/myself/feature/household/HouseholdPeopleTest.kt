package com.menash.myself.feature.household

import com.menash.myself.core.domain.model.Household
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HouseholdPeopleTest {
    private val alone = Household("h", "בית", ownerUid = "dana", memberUids = listOf("dana"), ownerEmail = "dana@example.com")
    private val both = alone.copy(memberUids = listOf("dana", "daniel"), partnerEmail = "daniel@example.com", partnerUid = "daniel")

    @Test
    fun theOwner_invitesUntilSomeoneJoined() {
        assertEquals(HouseholdPeople(PartnerState.NONE, null, canInvite = true), householdPeople(alone, "dana"))
        val invited = householdPeople(alone.copy(partnerEmail = "daniel@example.com"), "dana")
        assertEquals(HouseholdPeople(PartnerState.INVITED, "daniel@example.com", canInvite = true), invited)
        assertEquals(HouseholdPeople(PartnerState.CONNECTED, "daniel@example.com", canInvite = false), householdPeople(both, "dana"))
    }

    @Test
    fun theOneWhoJoined_seesTheOwner_notThemselves() {
        assertEquals(HouseholdPeople(PartnerState.CONNECTED, "dana@example.com", canInvite = false), householdPeople(both, "daniel"))
        assertNull(householdPeople(both.copy(ownerEmail = ""), "daniel").partnerEmail)
    }

    @Test
    fun anAddress_needsANameAndAHost() {
        assertTrue(isInviteEmail(" daniel@example.com "))
        listOf("", "daniel", "daniel@", "@example.com", "da niel@example.com", "daniel@example").forEach { assertFalse(it, isInviteEmail(it)) }
    }
}
