package app.tabletalk.android

import android.content.Context
import app.tabletalk.diagnostics.CrashReporter
import io.sentry.Sentry
import io.sentry.android.core.SentryAndroid
import io.sentry.android.core.SentryAndroidOptions
import java.io.File

/**
 * Sends crash reports to Sentry once started, with nothing but the crash itself.
 *
 * [reportsDir] is a directory only this reporter uses: Sentry queues unsent reports there, so
 * [stop] can delete exactly them. A blank [dsn] turns the reporter into a no-op.
 */
class SentryCrashReporter(
    private val context: Context,
    private val reportsDir: File,
    private val dsn: String,
) : CrashReporter {
    override fun start() {
        if (dsn.isBlank()) return
        SentryAndroid.init(context) { options ->
            options.dsn = dsn
            options.cacheDirPath = reportsDir.absolutePath
            options.release = "app.tabletalk@${BuildConfig.VERSION_NAME}+${BuildConfig.VERSION_CODE}"
            options.dist = BuildConfig.VERSION_CODE.toString()
            options.limitData()
            options.setBeforeSend { event, _ -> scrubbed(event) }
        }
    }

    override fun stop() {
        Sentry.close()
        reportsDir.deleteRecursively()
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
