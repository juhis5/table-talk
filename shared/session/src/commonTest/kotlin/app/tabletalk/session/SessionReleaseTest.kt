package app.tabletalk.session

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SessionReleaseTest {
    @Test
    fun `the host's link closes even when releasing the audio throws`() =
        tableTest {
            host.start()
            hostAudio.encoderCloseFailure = IllegalStateException("codec stuck")

            host.leave()

            assertTrue(link.isClosed)
            assertEquals(SessionState.Ended(null), host.state.value)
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
