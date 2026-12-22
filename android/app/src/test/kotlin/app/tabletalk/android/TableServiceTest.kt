package app.tabletalk.android

import android.Manifest.permission.RECORD_AUDIO
import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.Looper
import app.tabletalk.roster.ParticipantId
import app.tabletalk.roster.Roster
import app.tabletalk.session.LinkStats
import app.tabletalk.session.Session
import app.tabletalk.session.SessionState
import app.tabletalk.transport.Invite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowPowerManager
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A session that connects when started and is at the table once [activate] is called. */
internal class FakeSession : Session {
    override val state = MutableStateFlow<SessionState>(SessionState.Idle)
    override val stats = MutableStateFlow(LinkStats())
    override val invite = MutableStateFlow<Invite?>(null)
    var starts = 0

    override fun start() {
        starts++
        state.value = SessionState.Connecting
    }

    override fun leave() = end(null)

    fun activate() {
        state.value = SessionState.Active(Roster(), ownId = ParticipantId("host"))
    }

    fun end(reason: String?) {
        invite.value = null
        state.value = SessionState.Ended(reason)
    }
}

@RunWith(RobolectricTestRunner::class)
class TableServiceTest {
    private val application = RuntimeEnvironment.getApplication()
    private val session = FakeSession()
    private var releases = 0
    private val hosted = hosted { TableService.start(application, it) }

    @Before
    fun allowTheMicrophone() = shadowOf(application).grantPermissions(RECORD_AUDIO)

    // The service remembers the open table across tests.
    @AfterTest
    fun leaveTable() = hosted.leave()

    @Test
    fun aRefusedMicrophoneEndsTheTableBeforeItOpens() {
        shadowOf(application).denyPermissions(RECORD_AUDIO)
        hosted.start()

        val service = deliverStart()

        assertEquals(SessionState.Ended(NOT_ALLOWED), hosted.state.value)
        assertEquals(0, session.starts)
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun startingEntersTheForegroundAndThenStartsTheSession() {
        hosted.start()
        assertEquals(0, session.starts)

        val service = deliverStart()

        assertNotNull(shadowOf(service).lastForegroundNotification)
        assertEquals(1, session.starts)
        assertEquals(SessionState.Connecting, hosted.state.value)
        assertTrue(ShadowPowerManager.getLatestWakeLock().isHeld)
    }

    @Test
    fun stopsAndReleasesWhenTheSessionEnds() {
        hosted.start()
        val service = deliverStart()
        session.activate()

        session.end("The hotspot stopped")
        idle()

        assertEquals(SessionState.Ended("The hotspot stopped"), hosted.state.value)
        assertTrue(shadowOf(service).isForegroundStopped)
        assertTrue(shadowOf(service).notificationShouldRemoved)
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertEquals(1, releases)
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld)
    }

    @Test
    fun theLeaveActionEndsTheSession() {
        hosted.start()
        val service = deliverStart()
        val notification: Notification = shadowOf(service).lastForegroundNotification
        val leave = shadowOf(notification.actions.single().actionIntent).savedIntent

        service.onStartCommand(leave, 0, 2)
        idle()

        assertEquals(SessionState.Ended(null), hosted.state.value)
        // Its own start id, so that a newer start keeps the service alive.
        assertEquals(2, shadowOf(service).stopSelfId)

        service.onStartCommand(leave, 0, 3)

        assertEquals(3, shadowOf(service).stopSelfId)
    }

    @Test
    fun aSecondTableIsRefusedAndTheOpenOneKeepsRunning() {
        hosted.start()
        val service = deliverStart()
        val second = hosted { TableService.start(application, it) }

        second.start()
        idle()

        assertEquals(SessionState.Ended(ALREADY_OPEN), second.state.value)
        assertEquals(SessionState.Connecting, hosted.state.value)
        assertEquals(1, session.starts)
        assertFalse(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun aSecondTableIsRefusedWhileTheFirstWaitsForTheService() {
        val second = hosted { TableService.start(application, it) }
        hosted.start()

        second.start()
        deliverStart()

        assertEquals(SessionState.Ended(ALREADY_OPEN), second.state.value)
        assertEquals(SessionState.Connecting, hosted.state.value)
        assertEquals(1, releases)
    }

    @Test
    fun destroyingTheServiceEndsTheTable() {
        hosted.start()
        val service = deliverStart()

        service.onDestroy()

        assertEquals(SessionState.Ended(null), hosted.state.value)
        assertEquals(1, releases)
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld)
    }

    @Test
    fun releasingMayCloseTheThreadItRunsOn() {
        val thread = Executors.newSingleThreadExecutor()
        val dispatcher = thread.asCoroutineDispatcher()
        val table = HostedSession(session, CoroutineScope(dispatcher), {}, dispatcher::close)
        table.run()

        session.end("The hotspot stopped")

        val ended = runBlocking { withTimeout(5_000) { table.state.first { it is SessionState.Ended } } }
        assertEquals(SessionState.Ended("The hotspot stopped"), ended)
        assertTrue(thread.awaitTermination(5, TimeUnit.SECONDS))
    }

    @Test
    fun leavingBeforeTheServiceRanEndsWithoutStartingTheSession() {
        hosted.start()

        hosted.leave()
        val start = nextStart()
        val service = Robolectric.buildService(TableService::class.java, start).create().get()
        // Called directly: the controller would idle the looper, which stops the ended table at once.
        service.onStartCommand(start, 0, 1)

        // Android crashes an app whose service stops without ever entering the foreground.
        assertNotNull(shadowOf(service).lastForegroundNotification)
        idle()
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertEquals(SessionState.Ended(null), hosted.state.value)
        assertEquals(0, session.starts)
        assertEquals(1, releases)
    }

    @Test
    fun aRefusedForegroundEndsTheSessionWithAReason() {
        val refusals =
            listOf(SecurityException("no microphone"), IllegalStateException("in the background"))
        for (refusal in refusals) {
            releases = 0
            val table = hosted { TableService.start(application, it) }
            table.start()
            val controller = Robolectric.buildService(TableService::class.java, nextStart()).create()
            shadowOf(controller.get()).setThrowInStartForeground(refusal)

            controller.startCommand(0, 1)
            idle()

            assertEquals(SessionState.Ended(NOT_ALLOWED), table.state.value)
            assertTrue(shadowOf(controller.get()).isStoppedBySelf)
            assertEquals(1, releases)
        }
        assertEquals(0, session.starts)
    }

    @Test
    fun aRefusedServiceStartEndsTheSessionWithAReason() {
        val table = hosted { throw IllegalStateException("in the background") }

        table.start()

        assertEquals(SessionState.Ended(NOT_ALLOWED), table.state.value)
        assertNull(shadowOf(application).nextStartedService)
        assertEquals(1, releases)
    }

    private fun hosted(startService: (HostedSession) -> Unit) =
        HostedSession(
            session,
            scope = CoroutineScope(Dispatchers.Unconfined),
            startService = startService,
            release = { releases++ },
        )

    private fun nextStart(): Intent = shadowOf(application).nextStartedService

    private fun deliverStart(): Service {
        val service =
            Robolectric
                .buildService(TableService::class.java, nextStart())
                .create()
                .startCommand(0, 1)
                .get()
        idle()
        return service
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()
}
