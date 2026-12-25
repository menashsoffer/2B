package com.menash.myself.feature.household.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.feature.household.HouseholdPeople
import com.menash.myself.feature.household.InviteStatus
import com.menash.myself.feature.household.PartnerState
import com.menash.myself.testing.DarkQualifiers
import com.menash.myself.testing.SampleName
import com.menash.myself.testing.captureR2Screen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = DarkQualifiers)
class HouseholdScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun ui(state: PartnerState, email: String = "", invite: InviteStatus = InviteStatus.IDLE) = HouseholdUi(
        SampleName, "dana@example.com",
        HouseholdPeople(state, "daniel@example.com".takeIf { state != PartnerState.NONE }, canInvite = state != PartnerState.CONNECTED), null, email, invite,
    )

    @Test
    fun householdAlone_font10() = capture(1f, ui(PartnerState.NONE))

    @Test
    fun householdInvited_font10() = capture(1f, ui(PartnerState.INVITED, invite = InviteStatus.SENT))

    @Test
    fun householdTwo_font10() = capture(1f, ui(PartnerState.CONNECTED))

    @Test
    fun householdAlone_font13() = capture(1.3f, ui(PartnerState.NONE, "daniel@example.com", InviteStatus.FAILED))

    private fun capture(scale: Float, ui: HouseholdUi) =
        composeRule.captureR2Screen(darkTheme = true, fontScale = scale) { HouseholdContent(ui, HouseholdActions()) }

    @Test
    fun aGuest_isToldToSignIn_andAFailureIsSaid() {
        val shown = mutableStateOf(HouseholdUi(null, null, null))
        composeRule.setContent { MyApplicationTheme { HouseholdContent(shown.value, HouseholdActions()) } }
        composeRule.onNodeWithTag("household_guest").assertExists()
        shown.value = HouseholdUi(SampleName, "dana@example.com", null)
        composeRule.onNodeWithTag("household_loading").assertExists()
        shown.value = HouseholdUi(SampleName, "dana@example.com", null, loadError = "אין רשת")
        composeRule.onNodeWithText("אין רשת").assertExists()
    }

    @Test
    fun theInviteButton_waitsForAnAddress_andIsGoneOnceConnected() {
        var sent = 0
        val shown = mutableStateOf(ui(PartnerState.NONE))
        composeRule.setContent { MyApplicationTheme { HouseholdContent(shown.value, HouseholdActions(onInvite = { sent++ })) } }
        composeRule.onNodeWithTag("send_invite_button").assertIsNotEnabled()
        shown.value = ui(PartnerState.NONE, "daniel@example.com")
        composeRule.onNodeWithTag("send_invite_button").assertIsEnabled().performClick()
        assertEquals(1, sent)
        shown.value = ui(PartnerState.CONNECTED)
        composeRule.onAllNodesWithTag("partner_invite_card").assertCountEquals(0)
    }
}
