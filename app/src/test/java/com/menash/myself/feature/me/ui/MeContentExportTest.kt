package com.menash.myself.feature.me.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.menash.myself.core.designsystem.theme.MyApplicationTheme
import com.menash.myself.testing.LightQualifiers
import com.menash.myself.testing.SampleName
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The signed-in export row on «אני», including the working subtitle. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = LightQualifiers)
class MeContentExportTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val signedIn = MeState(
        signedIn = true,
        displayName = SampleName,
        email = "dana@example.com",
        versionName = "1.0",
        versionCode = 1,
    )

    @Test
    fun signedIn_exportRowIsShown() {
        composeRule.setContent {
            MyApplicationTheme { MeContent(signedIn, MeActions()) }
        }
        composeRule.onNodeWithTag("me_export").assertExists()
        composeRule.onNodeWithText("ייצוא לאקסל").assertExists()
        composeRule.onNodeWithText("כל הנתונים שלך בקובץ אחד").assertExists()
    }

    @Test
    fun signedIn_workingExportShowsThePreparingSubtitle() {
        composeRule.setContent {
            MyApplicationTheme { MeContent(signedIn.copy(exportWorking = true), MeActions()) }
        }
        composeRule.onNodeWithText("מכין את הקובץ…").assertExists()
    }
}
