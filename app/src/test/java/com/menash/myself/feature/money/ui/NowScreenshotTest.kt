package com.menash.myself.feature.money.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.core.designsystem.theme.appColors
import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.BankAccountEditor
import com.menash.myself.feature.money.BankAccountField
import com.menash.myself.feature.money.MoneySamples
import com.menash.myself.feature.money.NowView
import com.menash.myself.feature.money.bankAccountDraftOf
import com.menash.myself.feature.money.buildMoneyMonth
import com.menash.myself.feature.money.buildNowView
import com.menash.myself.feature.money.domain.BankAccount
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.captureR2Screen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.math.BigDecimal
import java.time.LocalDate

/** "עכשיו" goldens at font 1.0 and 1.3: an overdraft with a debt, the first visit, and the account sheet. Invented data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class NowScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val today = MoneySamples.today
    private val checking = BankAccount(
        id = "account-1", name = "עו״ש משותף", balance = Money(-412_350), asOf = today.minusDays(5),
        creditLine = Money(1_500_000), overdraftRatePercent = BigDecimal("11.5"),
    )
    private val savings = BankAccount(
        id = "account-2", name = "חשבון שני", balance = Money(820_000), asOf = today,
        creditRatePercent = BigDecimal("2.25"),
    )
    private val data = MoneySamples.filled.copy(bankAccounts = listOf(checking, savings))
    private val month = buildMoneyMonth(data, MoneySamples.month, today, null)
    private val view = month.bigPicture.now

    @Test fun now_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) { NowContent(view, NowActions()) }
    @Test fun now_font13() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.3f) { NowContent(view, NowActions()) }
    @Test fun nowEmpty_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) {
        NowContent(buildNowView(emptyList(), emptyList(), null, today), NowActions())
    }
    @Test fun nowForm_font10() = composeRule.captureR2Screen(darkTheme = false, fontScale = 1.0f) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.appColors.card)) {
            BankAccountForm(
                BankAccountEditor(bankAccountDraftOf(checking), isNew = false, invalid = BankAccountField.OVERDRAFT_RATE),
                onChange = {}, onSave = {}, onDelete = {},
            )
        }
    }

    @Test
    fun theVessel_drainsWithTheOverdraft() {
        val status = view.status!!
        // 15,000 line, 4,123.50 used: about 72% still free.
        assertEquals(0.725f, nowLevel(status, view.accounts), 0.01f)
        val inCredit = buildNowView(listOf(savings), emptyList(), null, today)
        assertEquals(0.85f, nowLevel(inCredit.status!!, inCredit.accounts))
        val noLine = buildNowView(listOf(checking.copy(creditLine = Money.ZERO)), emptyList(), null, today)
        assertEquals(0.04f, nowLevel(noLine.status!!, noLine.accounts))
    }

    @Test
    fun aTap_onAnAccount_opensItsSheet() {
        var edited: BankAccount? = null
        composeRule.setContent { MyApplicationTheme { NowContent(view, NowActions(onEdit = { edited = it })) } }
        composeRule.onNodeWithTag("now_content").performScrollToNode(hasTestTag("now_account_account-1"))
        composeRule.onNodeWithTag("now_account_account-1").performClick()
        assertEquals(checking, edited)
    }

    @Test
    fun noAccount_noStatus() {
        assertEquals(NowView(emptyList(), null, null, null), buildNowView(emptyList(), emptyList(), null, LocalDate.of(2026, 1, 1)))
    }
}
