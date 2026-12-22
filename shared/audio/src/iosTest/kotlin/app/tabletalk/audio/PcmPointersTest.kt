package app.tabletalk.audio

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ShortVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlin.test.Test
import kotlin.test.assertContentEquals

@OptIn(ExperimentalForeignApi::class)
class PcmPointersTest {
    @Test
    fun `samples survive the trip through a pointer`() {
        val sent = shortArrayOf(Short.MIN_VALUE, -1, 0, 1, Short.MAX_VALUE)
        val received = ShortArray(sent.size)

        memScoped {
            val pointer = allocArray<ShortVar>(sent.size)
            sent.writeTo(pointer)
            received.readFrom(pointer)
        }

        assertContentEquals(sent, received)
    }
}
