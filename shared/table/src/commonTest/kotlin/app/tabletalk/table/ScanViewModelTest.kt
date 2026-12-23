package app.tabletalk.table

import app.tabletalk.transport.Invite
import app.tabletalk.transport.InvitePayload
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val NOT_AN_INVITE = "That isn't a Table-talk code."
private const val UNREADABLE = "That code is damaged or from a newer version of Table-talk."
private const val OTHER_TRANSPORT = "This app can't join that kind of table yet."

@OptIn(ExperimentalCoroutinesApi::class)
class ScanViewModelTest {
    private val hotspot = Invite.Hotspot("Table 1", "secret", "192.168.49.1", 47_000)
    private val viewModel = ScanViewModel()

    private fun opened() = viewModel.also { it.openScanner() }

    @Test
    fun startsClosedWithItsLabels() {
        assertEquals(
            ScanUiState(
                isScannerOpen = false,
                title = "Join a table",
                hint = "Point the camera at the code on the host's phone.",
                cancelLabel = "Cancel",
                problem = null,
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun handsAHotspotInviteOverOnceAndCloses() {
        val scanner = opened()

        val first = scanner.scanned(InvitePayload.encode(hotspot))
        val second = scanner.scanned(InvitePayload.encode(hotspot))

        assertEquals(hotspot, first)
        assertNull(second)
        assertFalse(scanner.uiState.value.isScannerOpen)
    }

    @Test
    fun saysWhyACodeWasRefusedAndStaysOpen() {
        val valid = InvitePayload.encode(hotspot)
        val cases =
            listOf(
                "https://example.org" to NOT_AN_INVITE,
                valid.removeSuffix("&end=1") to UNREADABLE,
                valid.replace("v=1", "v=2") to UNREADABLE,
                valid.replace("t=hotspot", "t=carrier-pigeon") to UNREADABLE,
                valid.replace("port=47000", "port=0") to UNREADABLE,
                InvitePayload.encode(Invite.WifiAware("table")) to OTHER_TRANSPORT,
                InvitePayload.encode(Invite.PeerToPeer("table")) to OTHER_TRANSPORT,
            )

        for ((text, problem) in cases) {
            val scanner = opened()

            assertNull(scanner.scanned(text), text)
            assertEquals(problem, scanner.uiState.value.problem, text)
            assertTrue(scanner.uiState.value.isScannerOpen, text)
        }
    }

    @Test
    fun takesAGoodCodeAfterABadOne() {
        val scanner = opened()
        scanner.scanned("hello")

        assertEquals(hotspot, scanner.scanned(InvitePayload.encode(hotspot)))
        assertNull(scanner.uiState.value.problem)
    }

    @Test
    fun emitsNothingNewWhileTheSameBadCodeStaysInView() =
        runTest(UnconfinedTestDispatcher()) {
            val scanner = opened()
            val emitted = mutableListOf<ScanUiState>()
            backgroundScope.launch { scanner.uiState.toList(emitted) }

            repeat(3) { scanner.scanned("hello") }

            assertEquals(listOf(null, NOT_AN_INVITE), emitted.map { it.problem })
        }

    @Test
    fun ignoresCodesWhileClosed() {
        assertNull(viewModel.scanned(InvitePayload.encode(hotspot)))
        assertNull(viewModel.scanned("hello"))
        assertNull(viewModel.uiState.value.problem)
    }

    @Test
    fun forgetsTheProblemWhenClosed() {
        val scanner = opened()
        scanner.scanned("hello")

        scanner.closeScanner()

        assertFalse(scanner.uiState.value.isScannerOpen)
        assertNull(scanner.uiState.value.problem)
    }

    @Test
    fun saysWhichPermissionIsMissingWithoutOpening() {
        viewModel.microphoneRefused()
        assertEquals("Allow the microphone in Settings to join a table.", viewModel.uiState.value.problem)

        viewModel.cameraRefused()
        assertEquals("Allow the camera in Settings to scan the code.", viewModel.uiState.value.problem)
        assertFalse(viewModel.uiState.value.isScannerOpen)
    }

    @Test
    fun closesAndSaysSoWhenTheCameraFails() {
        val scanner = opened()

        scanner.cameraFailed()

        assertEquals("The camera isn't available, so the code can't be scanned.", scanner.uiState.value.problem)
        assertFalse(scanner.uiState.value.isScannerOpen)
    }

    @Test
    fun ignoresACameraFailureAfterClosing() {
        viewModel.cameraFailed()

        assertNull(viewModel.uiState.value.problem)
    }

    @Test
    fun forgetsARefusalWhenTheScannerOpens() {
        viewModel.cameraRefused()

        viewModel.openScanner()

        assertNull(viewModel.uiState.value.problem)
    }
}
