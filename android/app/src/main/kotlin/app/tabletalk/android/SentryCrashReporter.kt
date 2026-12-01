package app.tabletalk.android

import android.content.Context
import app.tabletalk.diagnostics.CrashReporter
import io.sentry.Sentry
import io.sentry.android.core.SentryAndroid
import io.sentry.android.core.SentryAndroidOptions
import java.io.File
import java.io.IOException

/**
 * Sends crash reports to Sentry once started, with nothing but the crash itself.
 *
 * [reportsDir] is a directory only this reporter uses: Sentry queues unsent reports there, so
 * [stop] can delete exactly them. A blank [dsn] turns the reporter into a no-op.
 *
 * The time of the first [start] is kept in the app's files until [stop], and events from before
 * it are dropped, so nothing from before consent or during an opted-out period is sent. The SDK's
 * installation id is scrubbed from every event, so it is never sent; [stop] deletes its file, but
 * the SDK caches the id in memory, so an opt-in in the same process reuses it.
 */
class SentryCrashReporter(
    private val context: Context,
    private val reportsDir: File,
    private val dsn: String,
    private val clock: () -> Long,
) : CrashReporter {
    private val consentTimeFile = File(context.filesDir, CONSENT_TIME_FILE)
    private var initOptions: SentryAndroidOptions? = null

    override fun start() {
        if (dsn.isBlank()) return
        val consentTimeMillis = consentTimeMillis() ?: return
        SentryAndroid.init(context) { options ->
            initOptions = options
            options.dsn = dsn
            options.cacheDirPath = reportsDir.absolutePath
            options.release = "app.tabletalk@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
            options.dist = BuildConfig.VERSION_CODE.toString()
            options.limitData()
            options.setBeforeSend { event, _ -> sentAfter(event, consentTimeMillis)?.let(::scrubbed) }
        }
    }

    /**
     * The saved consent time; a missing or malformed one is reset to now, so no older report slips
     * through. Null when the file can't be read or written: reporting then stays off rather than
     * run with no cutoff or crash the app.
     */
    private fun consentTimeMillis(): Long? =
        try {
            consentTimeFile.takeIf { it.exists() }?.readText()?.toLongOrNull()
                ?: clock().also { consentTimeFile.writeText(it.toString()) }
        } catch (_: IOException) {
            null
        }

    override fun stop() {
        // Nothing queued in memory may be sent after opting out, and the caller must not wait.
        initOptions?.apply {
            shutdownTimeoutMillis = 0
            flushTimeoutMillis = 0
        }
        initOptions = null
        Sentry.close()
        reportsDir.deleteRecursively()
        consentTimeFile.delete()
        File(context.filesDir, SDK_INSTALLATION_FILE).delete()
    }

    private companion object {
        const val CONSENT_TIME_FILE = "crash-reports-consent-time"

        // The name sentry-android 8.66.0 gives the file holding its persistent installation id.
        const val SDK_INSTALLATION_FILE = "INSTALLATION"
    }

    // Crashes and ANRs only: no sessions, breadcrumbs, screenshots, tracing, profiling or replay.
    private fun SentryAndroidOptions.limitData() {
        isEnableAutoSessionTracking = false
        isAnrEnabled = true
        maxBreadcrumbs = 0
        isEnableActivityLifecycleBreadcrumbs = false
        isEnableAppLifecycleBreadcrumbs = false
        isEnableSystemEventBreadcrumbs = false
        isEnableAppComponentBreadcrumbs = false
        isEnableNetworkEventBreadcrumbs = false
        isEnableUserInteractionBreadcrumbs = false
        isEnableUserInteractionTracing = false
        isEnableAutoActivityLifecycleTracing = false
        isAttachScreenshot = false
        isAttachViewHierarchy = false
        tracesSampleRate = null
        profilesSampleRate = null
        dataCollection.userInfo = false
    }
}
