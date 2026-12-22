package app.tabletalk.session

import app.tabletalk.roster.ParticipantId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private fun Phones.deliverFromBen(
    ben: Phones.Guest,
    sequences: Iterable<Int>,
) {
    val from = assertNotNull(ben.transport.link)
    sequences.forEach { link.deliver(from, audioPacket(1, it, level = 100)) }
}

private val BEN = ParticipantId("1")

class LinkStatsTest {
    @Test
    fun `stats are published every 250 ms`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            deliverFromBen(ben, 0..7)

            elapse(240)
            assertEquals(emptyList(), host.stats.value.senders)
            elapse(10)
            assertEquals(
                listOf(BEN),
                host.stats.value.senders
                    .map { it.id },
            )

            deliverFromBen(ben, listOf(9))
            elapse(240)
            assertEquals(
                0,
                host.stats.value.senders
                    .single()
                    .lossPercent,
            )
            elapse(10)
            assertEquals(
                10,
                host.stats.value.senders
                    .single()
                    .lossPercent,
            )
        }

    @Test
    fun `jitter ms is the buffer's depth and latency adds capture and unplayed output`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            hostAudio.speaker.bufferedSamples = 960
            elapse(240)
            deliverFromBen(ben, 0..7)

            elapse(10)

            // Playout took one of the eight frames on this tick.
            val expected = SenderStats(BEN, lossPercent = 0, jitterMs = 70, latencyMs = 10 + 70 + 20)
            assertEquals(listOf(expected), host.stats.value.senders)
            val ofBen =
                host.stats.value.senders
                    .single()
            assertEquals(70, ofBen.jitterMs)
            assertEquals(100, ofBen.latencyMs)
        }

    @Test
    fun `a long outage counts as loss although the buffer restarts`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            deliverFromBen(ben, 0..9)
            elapse(500)

            deliverFromBen(ben, 40..49)
            elapse(250)

            assertEquals(2, hostAudio.decoders.size)
            assertEquals(
                60,
                host.stats.value.senders
                    .single()
                    .lossPercent,
            )
        }

    @Test
    fun `a sender that starts over is counted afresh`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            deliverFromBen(ben, listOf(1000, 1002))
            deliverFromBen(ben, 0..3)

            elapse(250)

            assertEquals(
                0,
                host.stats.value.senders
                    .single()
                    .lossPercent,
            )
        }

    @Test
    fun `a guest sees stats for every other sender`() =
        tableTest {
            host.start()
            val ben = seatedGuest("Ben")
            val cleo = seatedGuest("Cleo")
            hostAudio.speak(level = 2000, frames = 8)
            cleo.audio.speak(level = 300, frames = 8)

            elapse(250)

            assertEquals(
                setOf(ParticipantId("0"), ParticipantId("2")),
                ben.session.stats.value.senders
                    .map { it.id }
                    .toSet(),
            )
        }

    @Test
    fun `an ended session has no stats`() =
        tableTest {
            host.start()
            val ben = seatedGuest()
            deliverFromBen(ben, 0..7)
            hostAudio.speak(level = 2000, frames = 8)
            elapse(250)

            host.leave()

            assertEquals(LinkStats(), host.stats.value)
            assertEquals(LinkStats(), ben.session.stats.value)
        }
}
