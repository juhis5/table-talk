package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal const val RELEASE_FAILED = "The microphone, speaker or connection didn't close cleanly"

/** Moves a [Session] through its states and releases what it holds, however it ends. */
internal class SessionLifecycle(
    private val scope: CoroutineScope,
) {
    private val mutableState = MutableStateFlow<SessionState>(SessionState.Idle)
    private var job: Job? = null

    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    /**
     * Runs [link] until it returns why the link was lost or [leave] is called, then calls [release].
     * Both run on the scope's dispatcher.
     */
    @OptIn(DelicateCoroutinesApi::class)
    fun start(
        link: suspend () -> String,
        release: () -> Unit,
    ) {
        if (!mutableState.compareAndSet(SessionState.Idle, SessionState.Connecting)) return
        // ATOMIC: a leave before the first dispatch must still reach the release below.
        job =
            scope.launch(start = CoroutineStart.ATOMIC) {
                var reason: String? = null
                try {
                    reason = failureOf(link)
                } finally {
                    end(reason, release)
                }
            }
    }

    // An adapter that throws, such as a hotspot that won't start, ends the session with a reason
    // the user can see instead of reading as a leave and crashing the caller's scope.
    private suspend fun failureOf(link: suspend () -> String): String =
        runCatching { link() }.getOrElse { failure ->
            if (failure is CancellationException || failure is Error) throw failure
            "The connection failed: ${failure.message ?: failure::class.simpleName}"
        }

    // A close that throws still ends the session, and says so when nothing else went wrong.
    private fun end(
        reason: String?,
        release: () -> Unit,
    ) {
        val failure = runCatching(release).exceptionOrNull()
        mutableState.value = SessionState.Ended(reason ?: failure?.let { RELEASE_FAILED })
        if (failure is Error) throw failure
    }

    fun activate(state: SessionState.Active) {
        mutableState.value = state
    }

    fun leave() {
        job?.cancel()
    }
}

/**
 * Passes everything [received] gives to [onEach] and calls [onFrame] once per frame duration,
 * until [received] completes.
 */
internal suspend fun <T> runLink(
    received: Flow<T>,
    onFrame: () -> Unit,
    onEach: (T) -> Unit,
) {
    coroutineScope {
        val clock =
            launch {
                while (true) {
                    delay(AudioFormat.FRAME_MILLIS.toLong())
                    onFrame()
                }
            }
        received.collect { onEach(it) }
        clock.cancel()
    }
}
