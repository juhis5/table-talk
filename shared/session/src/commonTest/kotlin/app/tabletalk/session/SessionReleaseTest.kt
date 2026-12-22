package app.tabletalk.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionReleaseTest {
    @Test
    fun `a link that throws while closing still ends the session and says so`() =
        tableTest {
            host.start()
            link.closeFailure = IllegalStateException("socket stuck")

            host.leave()

            assertEquals(SessionState.Ended(RELEASE_FAILED), host.state.value)
        }

    @Test
    fun `the host's link and decoders close even when releasing the encoder throws`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            ben.audio.speak(level = 1000)
            elapse(50)
            hostAudio.encoderCloseFailure = IllegalStateException("codec stuck")

            host.leave()

            assertTrue(link.isClosed)
            assertTrue(hostAudio.decoders.isNotEmpty())
            assertTrue(hostAudio.decoders.all { it.isClosed })
            assertEquals(SessionState.Ended(RELEASE_FAILED), host.state.value)
        }

    @Test
    fun `a guest's link closes even when releasing the audio throws`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            ben.audio.encoderCloseFailure = IllegalStateException("codec stuck")

            ben.session.leave()
            elapse(20)

            assertEquals(listOf("Ana"), host.names())
        }
}
