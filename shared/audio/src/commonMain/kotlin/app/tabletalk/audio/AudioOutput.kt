package app.tabletalk.audio

import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

/**
 * Speaker or earbud output. Shared code writes the decoded **Mix** into a ring buffer that the
 * platform's real-time output callback reads; that callback never runs Kotlin (ADR 0014).
 */
interface AudioOutput {
    /**
     * Starts the output callback reading the ring buffer. Calling it while started does nothing.
     * Throws when the speaker can't start; the session then ends with that reason.
     *
     * It is `startAudio` in Swift, like [AudioCapture.start].
     */
    @OptIn(ExperimentalObjCName::class)
    @ObjCName(swiftName = "startAudio")
    @Throws(Exception::class)
    fun start()

    /** Stops the output and empties the ring buffer. Calling it while stopped does nothing. */
    fun stop()

    /** Samples written and not yet taken by the output callback, for latency stats. */
    val bufferedSamples: Int

    /**
     * Copies [AudioFormat.SAMPLES_PER_FRAME] samples of [pcm] into the ring and returns true.
     * Returns false and drops them when the ring has no room.
     */
    fun write(pcm: ShortArray): Boolean
}
