package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import app.tabletalk.transport.GuestLink
import kotlinx.coroutines.channels.Channel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The session tests lean on these fakes, so they must behave like the real ports.
class FakeTableTest {
    @Test
    fun `each guest that attaches gets a new link`() {
        val host = FakeHost()

        val links = List(2) { host.attach(Channel(Channel.UNLIMITED)) }

        assertEquals(listOf(GuestLink(1), GuestLink(2)), links)
    }

    @Test
    fun `the speaker takes every frame it is given`() {
        assertTrue(FakeSpeaker().write(ShortArray(AudioFormat.SAMPLES_PER_FRAME)))
    }
}
