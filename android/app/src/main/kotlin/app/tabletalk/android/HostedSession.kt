package app.tabletalk.android

import app.tabletalk.session.Session
import app.tabletalk.session.SessionState
import app.tabletalk.transport.Invite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

// Names both causes, because Android refuses with a SecurityException for either.
internal const val NOT_ALLOWED =
    "Android didn't let the table start. Allow the microphone, keep Table Talk open and try again"
internal const val ALREADY_OPEN = "Another table is open. Leave it first"

/** Runs [enterForeground] and returns why Android refused it, as text to show, or null when it didn't. */
internal fun foregroundRefusal(enterForeground: () -> Unit): String? =
    try {
        enterForeground()
        null
    } catch (_: SecurityException) {
        NOT_ALLOWED
    } catch (_: IllegalStateException) {
        NOT_ALLOWED
    }

/**
 * A [Session] that runs inside [TableService]: [start] starts the service, which starts the session
 * once it is in the foreground. [release] frees what the table holds, once, when it has ended.
 *
 * Call [start] and [leave] on the main thread.
 */
class HostedSession internal constructor(
    private val session: Session,
    /** What guests need to join, while the table is open. */
    val invite: StateFlow<Invite?>,
    private val scope: CoroutineScope,
    private val startService: (HostedSession) -> Unit,
    private val release: () -> Unit,
) : Session by session {
    // Its own, because a table that never reached the session can still end with a reason.
    private val mutableState = MutableStateFlow<SessionState>(SessionState.Idle)
    private var isSessionStarted = false

    override val state: StateFlow<SessionState> = mutableState.asStateFlow()

    override fun start() {
        if (isSessionStarted || mutableState.value is SessionState.Ended) return
        foregroundRefusal { startService(this) }?.let(::refuse)
    }

    override fun leave() {
        if (isSessionStarted) session.leave() else end(SessionState.Ended(null))
    }

    /** The service is in the foreground, so the session may start. */
    internal fun run() {
        if (isSessionStarted || mutableState.value is SessionState.Ended) return
        isSessionStarted = true
        session.start()
        scope.launch {
            val ended =
                session.state
                    .onEach { if (it !is SessionState.Ended) mutableState.value = it }
                    .first { it is SessionState.Ended }
            end(ended)
        }
    }

    /** The service won't run this table, for [reason]. */
    internal fun refuse(reason: String) {
        if (isSessionStarted) session.leave() else end(SessionState.Ended(reason))
    }

    // Releases first, so whoever sees the table ended finds it freed.
    private fun end(ended: SessionState) {
        if (mutableState.value is SessionState.Ended) return
        try {
            release()
        } finally {
            mutableState.value = ended
        }
    }
}
