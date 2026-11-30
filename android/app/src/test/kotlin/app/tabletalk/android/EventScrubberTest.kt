package app.tabletalk.android

import io.sentry.SentryEvent
import io.sentry.protocol.Device
import io.sentry.protocol.Message
import io.sentry.protocol.SentryException
import io.sentry.protocol.User
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EventScrubberTest {
    private fun identifiedEvent() =
        SentryEvent().apply {
            user = User().apply { id = "installation-id" }
            serverName = "Ana's Pixel"
            contexts.setDevice(
                Device().apply {
                    id = "installation-id"
                    name = "Ana's Pixel"
                    model = "Pixel 8"
                },
            )
        }

    @Test
    fun dropsTheUserAndTheInstallationIdItCarries() {
        assertNull(scrubbed(identifiedEvent()).user)
    }

    @Test
    fun dropsTheServerName() {
        assertNull(scrubbed(identifiedEvent()).serverName)
    }

    @Test
    fun dropsTheDeviceNameAndIdButKeepsTheModel() {
        val device = scrubbed(identifiedEvent()).contexts.device

        assertNull(device?.name)
        assertNull(device?.id)
        assertEquals("Pixel 8", device?.model)
    }

    @Test
    fun dropsMessagesButKeepsTheExceptionType() {
        val event =
            SentryEvent().apply {
                message = Message().apply { formatted = "table of Ana" }
                exceptions =
                    listOf(
                        SentryException().apply {
                            type = "IllegalStateException"
                            value = "table of Ana"
                        },
                    )
            }

        val exception = scrubbed(event).exceptions?.single()

        assertNull(event.message)
        assertNull(exception?.value)
        assertEquals("IllegalStateException", exception?.type)
    }

    @Test
    fun passesAnEventWithoutIdentifiersThrough() {
        val event = SentryEvent()

        assertEquals(event, scrubbed(event))
    }

    @Test
    fun anEventOlderThanTheConsentTimeIsDropped() {
        assertNull(sentAfter(SentryEvent(Date(1_000)), consentTimeMillis = 2_000))
    }

    @Test
    fun anEventNewerThanTheConsentTimeIsKept() {
        val event = SentryEvent(Date(3_000))

        assertEquals(event, sentAfter(event, consentTimeMillis = 2_000))
    }

    @Test
    fun anEventWithoutATimeIsDropped() {
        val event = SentryEvent().apply { timestamp = null }

        assertNull(sentAfter(event, consentTimeMillis = 2_000))
    }
}
