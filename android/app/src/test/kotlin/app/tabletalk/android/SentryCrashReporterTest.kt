package app.tabletalk.android

import android.provider.Settings
import io.sentry.Sentry
import io.sentry.SentryEvent
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SentryCrashReporterTest {
    private val context = RuntimeEnvironment.getApplication()
    private val consentTimeFile get() = context.filesDir.resolve("crash-reports-consent-time")
    private val installationFile get() = context.filesDir.resolve("INSTALLATION")

    @get:Rule
    val folder = TemporaryFolder()

    @Before
    fun forgetTheSdksCachedInstallationId() {
        // The SDK caches the id in a static field and writes the file only the first time it makes one.
        Class.forName("io.sentry.android.core.Installation").getDeclaredField("deviceId").apply {
            isAccessible = true
            set(null, null)
        }
    }

    @After
    fun closeSdk() {
        Sentry.close()
    }

    @Test
    fun stopDeletesReportsQueuedOnThePhone() {
        val reportsDir = folder.newFolder("sentry")
        val queued = reportsDir.resolve("outbox/envelope").apply { parentFile?.mkdirs() }
        queued.writeText("queued crash report")

        SentryCrashReporter(context, reportsDir, dsn = "").stop()

        assertFalse(queued.exists())
        assertFalse(reportsDir.exists())
    }

    @Test
    fun stopLeavesOtherFilesOfTheAppAlone() {
        val reportsDir = folder.newFolder("sentry")
        val other = folder.newFile("other.txt")

        SentryCrashReporter(context, reportsDir, dsn = "").stop()

        assertTrue(other.exists())
    }

    @Test
    fun startWithoutADsnCreatesNoQueue() {
        val reportsDir = folder.root.resolve("sentry")

        SentryCrashReporter(context, reportsDir, dsn = "").start()

        assertFalse(reportsDir.exists())
        assertFalse(consentTimeFile.exists())
    }

    @Test
    fun aCapturedEventIsQueuedInTheReportsDirAndStopDeletesIt() {
        val reportsDir = folder.root.resolve("sentry")
        val reporter = SentryCrashReporter(context, reportsDir, DUMMY_DSN)
        reporter.start()

        captureAnEvent()

        assertTrue(reportsDir.walkTopDown().any { it.isFile }, "nothing queued in $reportsDir")

        reporter.stop()

        assertFalse(reportsDir.exists())
    }

    @Test
    fun aQueuedEventCarriesNoInstallationIdUserOrDeviceName() {
        Settings.Global.putString(context.contentResolver, Settings.Global.DEVICE_NAME, "Ana's Pixel")
        val reportsDir = folder.root.resolve("sentry")
        SentryCrashReporter(context, reportsDir, DUMMY_DSN).start()

        captureAnEvent()

        val installationId = installationFile.readText().trim()
        val queued = reportsDir.walkTopDown().filter { it.isFile }.joinToString("\n") { it.readText() }
        assertTrue(installationId.isNotBlank(), "the SDK wrote no installation id")
        assertTrue(queued.contains("\"device\""), "no device context to check: $queued")
        assertFalse(queued.contains(installationId), "installation id leaked: $queued")
        assertFalse(queued.contains("Ana's Pixel"), "device name leaked: $queued")
        assertFalse(queued.contains("\"user\""), "user leaked: $queued")
        assertFalse(queued.contains("server_name"), "server name leaked: $queued")
    }

    @Test
    fun stopDeletesTheSdksInstallationId() {
        val reporter = SentryCrashReporter(context, folder.root.resolve("sentry"), DUMMY_DSN)
        reporter.start()
        captureAnEvent()
        assertTrue(installationFile.exists(), "the SDK wrote no installation id")

        reporter.stop()

        assertFalse(installationFile.exists())
    }

    @Test
    fun startRecordsTheConsentTimeOnceAndStopDeletesIt() {
        val reporter = SentryCrashReporter(context, folder.root.resolve("sentry"), DUMMY_DSN)
        reporter.start()
        assertNotNull(consentTimeFile.readText().toLongOrNull())

        consentTimeFile.writeText("123")
        reporter.start()
        assertEquals("123", consentTimeFile.readText())

        reporter.stop()
        assertFalse(consentTimeFile.exists())
    }

    @Test
    fun anEventOlderThanTheConsentTimeIsDropped() {
        val event = SentryEvent(Date(1_000))

        assertNull(sentAfter(event, consentTimeMillis = 2_000))
    }

    @Test
    fun anEventNewerThanTheConsentTimeIsKept() {
        val event = SentryEvent(Date(3_000))

        assertEquals(event, sentAfter(event, consentTimeMillis = 2_000))
    }

    private fun captureAnEvent() {
        Sentry.captureException(IllegalStateException("boom"))
        Sentry.flush(FLUSH_MILLIS)
    }

    private companion object {
        const val DUMMY_DSN = "https://key@example.invalid/1"
        const val FLUSH_MILLIS = 5_000L
    }
}
