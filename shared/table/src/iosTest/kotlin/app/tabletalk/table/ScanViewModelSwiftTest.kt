package app.tabletalk.table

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
class ScanViewModelSwiftTest {
    @BeforeTest
    fun useTestMainDispatcher() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun currentUiStateFollowsOpening() {
        val viewModel = ScanViewModel()

        viewModel.openScanner()

        assertEquals(true, viewModel.currentUiState.isScannerOpen)
    }

    @Test
    fun watchUiStateDeliversEachStateUntilCancelled() {
        val viewModel = ScanViewModel()
        val seen = mutableListOf<Boolean>()
        val job = viewModel.watchUiState { seen += it.isScannerOpen }

        viewModel.openScanner()
        job.cancel()
        viewModel.closeScanner()

        assertEquals(listOf(false, true), seen)
    }
}
