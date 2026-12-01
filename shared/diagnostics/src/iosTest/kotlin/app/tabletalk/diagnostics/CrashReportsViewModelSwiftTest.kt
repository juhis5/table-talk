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

@OptIn(ExperimentalCoroutinesApi::class)
class CrashReportsViewModelSwiftTest {
    private lateinit var viewModel: CrashReportsViewModel

    @BeforeTest
    fun createViewModelOnTestMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel =
            CrashReportsViewModel(
                object : ConsentStore {
                    override var consent = CrashReportConsent.NotAsked
                },
                object : CrashReporter {
                    override fun start() = Unit

                    override fun stop() = Unit
                },
            )
    }

    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun currentUiStateFollowsTheAnswer() {
        viewModel.allow()

        assertEquals(true, viewModel.currentUiState.isEnabled)
    }

    @Test
    fun watchUiStateDeliversEachStateUntilCancelled() {
        val seen = mutableListOf<Boolean>()
        val job = viewModel.watchUiState { seen += it.showFirstLaunchQuestion }

        viewModel.decline()
        job.cancel()
        viewModel.allow()

        assertEquals(listOf(true, false), seen)
    }
}
