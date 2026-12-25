package com.menash.myself.feature.household

import com.menash.myself.core.domain.model.Household

/** The other person of the home, as the signed-in one sees them. */
enum class PartnerState { NONE, INVITED, CONNECTED }

/** Who lives in the home, told from the side of the person looking at it. */
data class HouseholdPeople(
    val partner: PartnerState,
    val partnerEmail: String?,
    /** Only the owner may invite, and only while nobody has joined. */
    val canInvite: Boolean,
)

fun householdPeople(household: Household, myUid: String): HouseholdPeople {
    val owner = household.ownerUid == myUid
    // To the one who was invited, the other person is the owner, never their own address.
    val other = (if (owner) household.partnerEmail else household.ownerEmail).takeIf { it.isNotBlank() }
    val state = when {
        household.isShared -> PartnerState.CONNECTED
        owner && other != null -> PartnerState.INVITED
        else -> PartnerState.NONE
    }
    return HouseholdPeople(state, other, canInvite = owner && state != PartnerState.CONNECTED)
}

/** Good enough to send: something, an at sign, and a dotted host, without spaces. */
fun isInviteEmail(text: String): Boolean = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""").matches(text.trim())

/** Where the invitation stands. The screen says "sent" only once the server took it. */
enum class InviteStatus { IDLE, SENDING, SENT, FAILED }
