package app.tabletalk.audio

import kotlin.experimental.ExperimentalObjCName
import kotlin.native.ObjCName

/**
 * Microphone input. The platform's real-time callback writes 16-bit PCM into a ring buffer and
 * never runs Kotlin (ADR 0014). Shared code calls [read] on its audio-processing thread once per
 * [AudioFormat.FRAME_MILLIS].
 */
interface AudioCapture {
    /**
     * Starts the microphone and the ring buffer filling. Calling it while started does nothing.
     * Throws when the microphone can't start; the session then ends with that reason.
     *
     * It is `startAudio` in Swift, where a plain `start()` elsewhere would otherwise become `start_()`.
     */
    @OptIn(ExperimentalObjCName::class)
    @ObjCName(swiftName = "startAudio")
    @Throws(Exception::class)
    fun start()

    /** Stops the microphone and empties the ring buffer. Calling it while stopped does nothing. */
    fun stop()

    /**
     * Fills [pcm] with the next [AudioFormat.SAMPLES_PER_FRAME] samples and returns true. Returns
     * false and leaves [pcm] untouched when fewer samples are buffered.
     */
    fun read(pcm: ShortArray): Boolean
}
