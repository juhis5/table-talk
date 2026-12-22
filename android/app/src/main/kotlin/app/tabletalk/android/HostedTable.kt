package app.tabletalk.android

import android.content.Context
import android.os.Process
import app.tabletalk.session.HostSession
import app.tabletalk.session.SessionAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExecutorCoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import java.util.concurrent.Executors

/** Tables hosted on this phone, kept running with the screen locked by [TableService]. */
class HostedTable(
    context: Context,
) {
    private val appContext = context.applicationContext

    /** A new table, not yet open. It holds native memory and a thread until it is left or ends. */
    fun newSession(): HostedSession {
        val thread = audioThread()
        val scope = CoroutineScope(thread)
        val voice = VoiceAudio(appContext)
        val transport = HotspotTransport(appContext)
        val encoder = OpusEncoder()
        val host =
            HostSession(
                AndroidDeviceName(appContext.contentResolver).current(),
                transport,
                SessionAudio(voice.capture, voice.output, encoder, ::OpusDecoder),
                scope,
            )
        return HostedSession(
            host,
            host.invite,
            scope,
            startService = { TableService.start(appContext, it) },
            // A table left before it started never closed the transport and the encoder itself.
            // Nested, so one that fails to close doesn't keep the others open.
            release = { thread.use { voice.use { encoder.use { transport.close() } } } },
        )
    }

    // Scheduled, so the 10 ms ticks are timed on this thread and not handed over from another.
    private fun audioThread(): ExecutorCoroutineDispatcher =
        Executors
            .newSingleThreadScheduledExecutor { work ->
                Thread(
                    {
                        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
                        work.run()
                    },
                    "table-audio",
                )
            }.asCoroutineDispatcher()
}
