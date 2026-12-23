package app.tabletalk.table

import androidx.lifecycle.ViewModel
import app.tabletalk.transport.Invite
import app.tabletalk.transport.InviteDecoding
import app.tabletalk.transport.InvitePayload
import app.tabletalk.transport.InviteRejection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What joining by QR code shows; both apps render the same state, strings included. */
data class ScanUiState(
    val isScannerOpen: Boolean,
    val title: String,
    val hint: String,
    val cancelLabel: String,
    /**
     * Why joining isn't going ahead. The scanner shows it while open; without the microphone or
     * camera the scanner is closed, so the table screen shows it then.
     */
    val problem: String?,
)

private val CLOSED =
    ScanUiState(
        isScannerOpen = false,
        title = "Join a table",
        hint = "Point the camera at the code on the host's phone.",
        cancelLabel = "Cancel",
        problem = null,
    )

/**
 * Joining a table by scanning the host's QR code. The app asks for the microphone and camera, then
 * calls [openScanner] and passes every scanned text to [scanned].
 */
class ScanViewModel : ViewModel() {
    private val state = MutableStateFlow(CLOSED)

    val uiState: StateFlow<ScanUiState> = state.asStateFlow()

    fun openScanner() {
        state.value = CLOSED.copy(isScannerOpen = true)
    }

    /** Closes the scanner and forgets its problem. */
    fun closeScanner() {
        state.value = CLOSED
    }

    fun cameraRefused() = refuse("Allow the camera in Settings to scan the code.")

    /** The camera can't be used although it is allowed. Closes the scanner; ignored once it is closed. */
    fun cameraFailed() {
        if (state.value.isScannerOpen) refuse("The camera isn't available, so the code can't be scanned.")
    }

    fun microphoneRefused() = refuse("Allow the microphone in Settings to join a table.")

    /**
     * Returns the invite in [text] and closes the scanner when it is one this app can join.
     * Returns null otherwise, and always while the scanner is closed, so one scan joins once.
     */
    fun scanned(text: String): Invite.Hotspot? {
        if (!state.value.isScannerOpen) return null
        return when (val decoded = InvitePayload.decode(text)) {
            is InviteDecoding.Rejected -> {
                report(problemFor(decoded.reason))
                null
            }

            is InviteDecoding.Decoded -> {
                join(decoded.invite)
            }
        }
    }

    private fun join(invite: Invite): Invite.Hotspot? {
        if (invite !is Invite.Hotspot) {
            report("This app can't join that kind of table yet.")
            return null
        }
        closeScanner()
        return invite
    }

    private fun refuse(problem: String) {
        state.value = CLOSED.copy(problem = problem)
    }

    // The camera reports a code many times a second; an equal state isn't emitted again.
    private fun report(problem: String) = state.update { it.copy(problem = problem) }

    private fun problemFor(reason: InviteRejection) =
        when (reason) {
            InviteRejection.WRONG_SCHEME -> {
                "That isn't a Table-talk code."
            }

            InviteRejection.TRUNCATED,
            InviteRejection.UNSUPPORTED_VERSION,
            InviteRejection.UNKNOWN_TRANSPORT,
            InviteRejection.MISSING_FIELD,
            InviteRejection.BAD_PORT,
            InviteRejection.BAD_SSID,
            InviteRejection.BAD_ENCODING,
            -> {
                "That code is damaged or from a newer version of Table-talk."
            }
        }
}
