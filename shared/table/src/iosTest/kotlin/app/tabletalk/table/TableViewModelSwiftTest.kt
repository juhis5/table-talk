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
class TableViewModelSwiftTest {
    private lateinit var viewModel: TableViewModel

    @BeforeTest
    fun createViewModelOnTestMainDispatcher() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel =
            TableViewModel(
                object : DeviceName {
                    override fun current() = "Ana's iPhone"
                },
            )
    }

    @AfterTest
    fun restoreMainDispatcher() = Dispatchers.resetMain()

    @Test
    fun currentUiStateFollowsJoining() {
        viewModel.join()

        assertEquals(listOf("Ana's iPhone"), viewModel.currentUiState.participantNames)
    }

    @Test
    fun watchUiStateDeliversEachStateUntilCancelled() {
        val seen = mutableListOf<Boolean>()
        val job = viewModel.watchUiState { seen += it.isJoined }

        viewModel.join()
        job.cancel()
        viewModel.leave()

        assertEquals(listOf(false, true), seen)
    }
}
