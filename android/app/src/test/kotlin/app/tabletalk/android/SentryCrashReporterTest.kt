package app.tabletalk.android

import android.provider.Settings
import io.sentry.Sentry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SentryCrashReporterTest {
    private val context = RuntimeEnvironment.getApplication()
    private val consentTimeFile get() = context.filesDir.resolve("crash-reports-consent-time")
    private val installationFile get() = context.filesDir.resolve("INSTALLATION")

    private var now = 10_000L
    private val clock = { now }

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

        SentryCrashReporter(context, reportsDir, dsn = "", clock = clock).stop()

        assertFalse(queued.exists())
        assertFalse(reportsDir.exists())
    }

    @Test
    fun stopLeavesOtherFilesOfTheAppAlone() {
        val reportsDir = folder.newFolder("sentry")
        val other = folder.newFile("other.txt")

        SentryCrashReporter(context, reportsDir, dsn = "", clock = clock).stop()

        assertTrue(other.exists())
    }

    @Test
    fun startWithoutADsnCreatesNoQueue() {
        val reportsDir = folder.root.resolve("sentry")

        SentryCrashReporter(context, reportsDir, dsn = "", clock = clock).start()

        assertFalse(reportsDir.exists())
        assertFalse(consentTimeFile.exists())
    }

    @Test
    fun aCapturedEventIsQueuedInTheReportsDirAndStopDeletesIt() {
        val reportsDir = folder.root.resolve("sentry")
        val reporter = SentryCrashReporter(context, reportsDir, REFUSING_DSN, clock)
        reporter.start()

        captureAnEvent()

        assertTrue(queuedText(reportsDir).contains(EXCEPTION_TYPE), "nothing queued in $reportsDir")

        reporter.stop()

        assertFalse(reportsDir.exists())
    }

    @Test
    fun aQueuedEventCarriesNoInstallationIdUserOrDeviceName() {
        Settings.Global.putString(context.contentResolver, Settings.Global.DEVICE_NAME, "Ana's Pixel")
        val reportsDir = folder.root.resolve("sentry")
        SentryCrashReporter(context, reportsDir, REFUSING_DSN, clock).start()

        captureAnEvent()

        val installationId = installationFile.readText().trim()
        val queued = queuedText(reportsDir)
        assertTrue(installationId.isNotBlank(), "the SDK wrote no installation id")
        assertTrue(queued.contains("\"device\""), "no device context to check: $queued")
        assertFalse(queued.contains(installationId), "installation id leaked: $queued")
        assertFalse(queued.contains("Ana's Pixel"), "device name leaked: $queued")
        assertFalse(queued.contains("\"user\""), "user leaked: $queued")
        assertFalse(queued.contains("server_name"), "server name leaked: $queued")
        assertFalse(queued.contains(EXCEPTION_MESSAGE), "exception message leaked: $queued")
    }

    @Test
    fun stopDeletesTheSdksInstallationId() {
        val reporter = SentryCrashReporter(context, folder.root.resolve("sentry"), REFUSING_DSN, clock)
        reporter.start()
        captureAnEvent()
        assertTrue(installationFile.exists(), "the SDK wrote no installation id")

        reporter.stop()

        assertFalse(installationFile.exists())
    }

    @Test
    fun anEventCapturedBeforeTheConsentTimeIsNotQueued() {
        val reportsDir = folder.root.resolve("sentry")
        consentTimeFile.writeText((System.currentTimeMillis() + A_DAY_MILLIS).toString())
        SentryCrashReporter(context, reportsDir, REFUSING_DSN, clock).start()

        captureAnEvent()

        assertFalse(queuedText(reportsDir).contains(EXCEPTION_TYPE), "an event from before consent was queued")
    }

    @Test
    fun anUnreadableConsentTimeIsResetToTheClockTime() {
        consentTimeFile.writeText("12")
        consentTimeFile.appendText("x")

        SentryCrashReporter(context, folder.root.resolve("sentry"), REFUSING_DSN, clock).start()

        assertEquals("10000", consentTimeFile.readText())
    }

    @Test
    fun anUnreadableConsentTimeFileLeavesReportingOffWithoutCrashing() {
        val reportsDir = folder.root.resolve("sentry")
        consentTimeFile.mkdirs()

        SentryCrashReporter(context, reportsDir, REFUSING_DSN, clock).start()
        captureAnEvent()

        assertFalse(Sentry.isEnabled())
        assertFalse(reportsDir.exists())
        consentTimeFile.delete()
    }

    @Test
    fun startRecordsTheClockTimeAsTheConsentTime() {
        SentryCrashReporter(context, folder.root.resolve("sentry"), REFUSING_DSN, clock).start()

        assertEquals("10000", consentTimeFile.readText())
    }

    @Test
    fun startRecordsTheConsentTimeOnceAndStopDeletesIt() {
        val reporter = SentryCrashReporter(context, folder.root.resolve("sentry"), REFUSING_DSN, clock)
        reporter.start()
        assertNotNull(consentTimeFile.readText().toLongOrNull())

        consentTimeFile.writeText("123")
        reporter.start()
        assertEquals("123", consentTimeFile.readText())

        reporter.stop()
        assertFalse(consentTimeFile.exists())
    }

    private fun queuedText(reportsDir: File): String {
        val files = reportsDir.walkTopDown().filter { it.isFile }
        return files.joinToString("\n") { it.readText() }
    }

    private fun captureAnEvent() {
        Sentry.captureException(IllegalStateException(EXCEPTION_MESSAGE))
        Sentry.flush(FLUSH_MILLIS)
    }

    private companion object {
        // Port 9 on loopback refuses connections, so no test sends anything off the machine.
        const val REFUSING_DSN = "http://key@127.0.0.1:9/1"
        const val FLUSH_MILLIS = 5_000L
        const val A_DAY_MILLIS = 86_400_000L
        const val EXCEPTION_TYPE = "IllegalStateException"
        const val EXCEPTION_MESSAGE = "table of Ana"
    }
}
