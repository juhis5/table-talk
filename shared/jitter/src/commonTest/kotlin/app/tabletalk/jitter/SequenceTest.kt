package app.tabletalk.jitter

import kotlin.test.Test
import kotlin.test.assertEquals

class SequenceTest {
    @Test
    fun measuresSignedDistanceAcrossTheWrap() {
        val cases =
            listOf(
                Triple(5, 6, 1),
                Triple(6, 5, -1),
                Triple(65535, 0, 1),
                Triple(0, 65535, -1),
                Triple(65530, 4, 10),
                Triple(7, 7, 0),
                Triple(0, 32767, 32767),
                Triple(0, 32768, -32768),
            )

        for ((from, to, expected) in cases) {
            assertEquals(expected, sequenceDistance(from, to), "from $from to $to")
        }
    }

    @Test
    fun measuresSignedTimestampDistanceAcrossTheWrap() {
        val cases =
            listOf(
                Triple(0L, 480L, 480L),
                Triple(480L, 0L, -480L),
                Triple(0xFFFFFFFFL, 479L, 480L),
                Triple(479L, 0xFFFFFFFFL, -480L),
                Triple(0xFFFFFF00L, 0xFFL, 0x1FFL),
                Triple(0L, 0x7FFFFFFFL, 0x7FFFFFFFL),
                Triple(0L, 0x80000000L, -0x80000000L),
            )

        for ((from, to, expected) in cases) {
            assertEquals(expected, timestampDistance(from, to), "from $from to $to")
        }
    }
}
