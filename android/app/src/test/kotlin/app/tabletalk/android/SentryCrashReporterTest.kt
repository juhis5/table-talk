package app.tabletalk.android

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SentryCrashReporterTest {
    private val context = RuntimeEnvironment.getApplication()

    @get:Rule
    val folder = TemporaryFolder()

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
    }
}
