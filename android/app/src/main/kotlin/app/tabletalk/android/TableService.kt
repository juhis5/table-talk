package app.tabletalk.android

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import app.tabletalk.session.SessionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val ACTION_LEAVE = "app.tabletalk.android.LEAVE"
private const val NOTIFICATION_ID = 1

// Longer than any table: only a backstop for a lock that was never released.
private const val WAKE_LOCK_LIMIT_MS = 12 * 60 * 60 * 1000L

/**
 * The foreground service that keeps a [HostedSession] running with the screen locked and the app in
 * the background. It starts the session, holds the CPU awake for it and stops when it ends.
 */
internal class TableService : Service() {
    private val scope = MainScope()
    private var table: HostedSession? = null
    private var watching: Job? = null
    private var latestStartId = 0

    private val openTable get() = table?.takeUnless { it.state.value is SessionState.Ended }

    // The 10 ms audio ticks run on an ordinary thread, which stops when the CPU sleeps.
    private val wakeLock by lazy {
        getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tabletalk:table")
            .apply { setReferenceCounted(false) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        latestStartId = startId
        if (intent?.action == ACTION_LEAVE) leaveTable() else host(requested)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        table?.leave()
        scope.cancel()
        releaseWakeLock()
    }

    // Android crashes an app that starts a foreground service and never enters the foreground, so
    // this does that even for a table that has already ended.
    private fun host(next: HostedSession?) {
        val refusal = foregroundRefusal(::enterForeground)
        if (refusal != null) next?.refuse(refusal)
        if (refusal != null || next == null) return finish()
        if (next !== table) watch(next)
        wakeLock.acquire(WAKE_LOCK_LIMIT_MS)
        next.run()
    }

    private fun enterForeground() {
        val notification = tableNotification(this, Intent(this, TableService::class.java).setAction(ACTION_LEAVE))
        startForeground(NOTIFICATION_ID, notification)
        // Android 14 checks this itself; before that the table would open and only then fail.
        enforceCallingOrSelfPermission(Manifest.permission.RECORD_AUDIO, null)
    }

    private fun watch(next: HostedSession) {
        watching?.cancel()
        table = next
        watching =
            scope.launch {
                next.state.first { it is SessionState.Ended }
                finish()
            }
    }

    private fun leaveTable() {
        openTable?.leave() ?: finish()
    }

    private fun finish() {
        if (requested?.state?.value is SessionState.Ended) requested = null
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // Not plain stopSelf(): a newer start may be on its way, and it must find the service alive.
        stopSelf(latestStartId)
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    companion object {
        // The table that is open or about to be. Only the main thread touches it.
        private var requested: HostedSession? = null

        fun start(
            context: Context,
            table: HostedSession,
        ) {
            val current = requested?.takeUnless { it.state.value is SessionState.Ended }
            // Refused, not swapped in: Android gives an app one hotspot, and the first table holds it.
            if (current != null && current !== table) return table.refuse(ALREADY_OPEN)
            requested = table
            context.startForegroundService(Intent(context, TableService::class.java))
        }
    }
}
