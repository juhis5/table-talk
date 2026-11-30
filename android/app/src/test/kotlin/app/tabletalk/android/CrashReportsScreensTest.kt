package app.tabletalk.android

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.tabletalk.diagnostics.CrashReportsUiState
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class CrashReportsScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val question =
        CrashReportsUiState(
            showFirstLaunchQuestion = true,
            questionTitle = "Send crash reports?",
            questionBody = "Reports never contain audio or personal data.",
            allowLabel = "Allow",
            declineLabel = "Don't allow",
            settingsButtonLabel = "Settings",
            settingsTitle = "Settings",
            switchLabel = "Send crash reports",
            isEnabled = false,
        )

    @Test
    fun theQuestionShowsItsTextAndReportsAllow() {
        var allows = 0
        compose.setContent { TableTalkTheme { FirstLaunchQuestion(question, onAllow = { allows++ }, onDecline = {}) } }

        compose.onNodeWithText("Send crash reports?").assertExists()
        compose.onNodeWithText("Reports never contain audio or personal data.").assertExists()
        compose.onNodeWithText("Allow").performClick()

        assertEquals(1, allows)
    }

    @Test
    fun theQuestionReportsDecline() {
        var declines = 0
        compose.setContent {
            TableTalkTheme { FirstLaunchQuestion(question, onAllow = {}, onDecline = { declines++ }) }
        }

        compose.onNodeWithText("Don't allow").performClick()

        assertEquals(1, declines)
    }

    @Test
    fun theSwitchShowsTheSavedAnswer() {
        compose.setContent {
            TableTalkTheme { SettingsScreen(question.copy(isEnabled = true), onAllow = {}, onDecline = {}) }
        }

        compose.onNodeWithText("Settings").assertExists()
        compose.onNodeWithText("Send crash reports").assertIsOn()
    }

    @Test
    fun switchingOnAllows() {
        val answers = mutableListOf<String>()
        compose.setContent {
            TableTalkTheme {
                SettingsScreen(question, onAllow = { answers += "allow" }, onDecline = { answers += "decline" })
            }
        }

        compose.onNodeWithText("Send crash reports").assertIsOff().performClick()

        assertEquals(listOf("allow"), answers)
    }

    @Test
    fun switchingOffDeclines() {
        val answers = mutableListOf<String>()
        compose.setContent {
            TableTalkTheme {
                SettingsScreen(
                    question.copy(isEnabled = true),
                    onAllow = { answers += "allow" },
                    onDecline = { answers += "decline" },
                )
            }
        }

        compose.onNodeWithText("Send crash reports").assertIsOn().performClick()

        assertEquals(listOf("decline"), answers)
    }
}
