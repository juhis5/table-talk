package app.tabletalk.diagnostics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CrashReportsViewModelTest {
    private class FakeConsentStore(
        override var consent: CrashReportConsent,
    ) : ConsentStore

    private class FakeCrashReporter : CrashReporter {
        val calls = mutableListOf<String>()

        override fun start() {
            calls += "start"
        }

        override fun stop() {
            calls += "stop"
        }
    }

    private val reporter = FakeCrashReporter()

    @BeforeTest
    fun useTestMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    private fun viewModel(consent: CrashReportConsent): Pair<CrashReportsViewModel, FakeConsentStore> {
        val store = FakeConsentStore(consent)
        return CrashReportsViewModel(store, reporter) to store
    }

    @Test
    fun asksTheQuestionAndStartsNothingBeforeTheUserAnswers() {
        val (viewModel, store) = viewModel(CrashReportConsent.NotAsked)

        val state = viewModel.uiState.value

        assertTrue(state.showFirstLaunchQuestion)
        assertFalse(state.isEnabled)
        assertEquals(emptyList(), reporter.calls)
        assertEquals(CrashReportConsent.NotAsked, store.consent)
    }

    @Test
    fun startsTheReporterOnLaunchWhenTheUserAlreadyAllowed() {
        val (viewModel, _) = viewModel(CrashReportConsent.Allowed)

        assertEquals(listOf("start"), reporter.calls)
        assertFalse(viewModel.uiState.value.showFirstLaunchQuestion)
        assertTrue(viewModel.uiState.value.isEnabled)
    }

    @Test
    fun stopsTheReporterOnLaunchWhenTheUserAlreadyDeclined() {
        val (viewModel, _) = viewModel(CrashReportConsent.Declined)

        assertEquals(listOf("stop"), reporter.calls)
        assertFalse(viewModel.uiState.value.showFirstLaunchQuestion)
        assertFalse(viewModel.uiState.value.isEnabled)
    }

    @Test
    fun allowingClearsLeftoversStartsTheReporterRemembersTheAnswerAndClosesTheQuestion() {
        val (viewModel, store) = viewModel(CrashReportConsent.NotAsked)

        viewModel.allow()

        assertEquals(listOf("stop", "start"), reporter.calls)
        assertEquals(CrashReportConsent.Allowed, store.consent)
        assertFalse(viewModel.uiState.value.showFirstLaunchQuestion)
        assertTrue(viewModel.uiState.value.isEnabled)
    }

    @Test
    fun decliningStopsTheReporterRemembersTheAnswerAndClosesTheQuestion() {
        val (viewModel, store) = viewModel(CrashReportConsent.NotAsked)

        viewModel.decline()

        assertEquals(listOf("stop"), reporter.calls)
        assertEquals(CrashReportConsent.Declined, store.consent)
        assertFalse(viewModel.uiState.value.showFirstLaunchQuestion)
        assertFalse(viewModel.uiState.value.isEnabled)
    }

    @Test
    fun switchingOffStopsTheReporterAndRemembersTheAnswer() {
        val (viewModel, store) = viewModel(CrashReportConsent.Allowed)

        viewModel.decline()

        assertEquals(listOf("start", "stop"), reporter.calls)
        assertEquals(CrashReportConsent.Declined, store.consent)
        assertFalse(viewModel.uiState.value.isEnabled)
    }

    @Test
    fun switchingOnStartsTheReporterAndRemembersTheAnswer() {
        val (viewModel, store) = viewModel(CrashReportConsent.Declined)

        viewModel.allow()

        assertEquals(listOf("stop", "stop", "start"), reporter.calls)
        assertEquals(CrashReportConsent.Allowed, store.consent)
        assertTrue(viewModel.uiState.value.isEnabled)
    }

    @Test
    fun switchingOnFromTheUnansweredStateAlsoClosesTheQuestion() {
        val (viewModel, _) = viewModel(CrashReportConsent.NotAsked)

        viewModel.allow()

        assertFalse(viewModel.uiState.value.showFirstLaunchQuestion)
    }

    @Test
    fun carriesEveryStringTheScreensShow() {
        val state = viewModel(CrashReportConsent.NotAsked).first.uiState.value

        assertEquals(
            listOf(
                "Send crash reports?",
                "Reports never contain audio or personal data, and are sent later when the phone is online.",
                "Allow",
                "Don't allow",
                "Settings",
                "Settings",
                "Send crash reports",
            ),
            listOf(
                state.questionTitle,
                state.questionBody,
                state.allowLabel,
                state.declineLabel,
                state.settingsButtonLabel,
                state.settingsTitle,
                state.switchLabel,
            ),
        )
    }
}
