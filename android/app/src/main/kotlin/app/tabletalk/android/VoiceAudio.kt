package app.tabletalk.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import app.tabletalk.audio.AudioCapture
import app.tabletalk.audio.AudioOutput

// Ring sizes, powers of two at 48 kHz. Capture: 85 ms, so a stalled audio-processing thread loses
// nothing for a few ticks; the reader drains it on every tick, so it adds no standing delay.
private const val CAPTURE_CAPACITY_SAMPLES = 4096

// Output: 43 ms, room for 4 whole frames. Everything queued here is latency (ADR 0015).
private const val OUTPUT_CAPACITY_SAMPLES = 2048

/**
 * The phone's microphone and earbuds on Oboe, as the [capture] and [output] a session takes. While
 * either runs, the phone is in communication mode and routed to a headset if one is there.
 *
 * [capture] needs the RECORD_AUDIO permission. Both throw [IllegalStateException] from `start` when
 * they can't run. [close] frees the native memory; neither can start after it.
 */
class VoiceAudio(
    context: Context,
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val input =
        VoiceStream(isInput = true, CAPTURE_CAPACITY_SAMPLES, withSession = VoiceEffects.areAvailable())
    private val speaker = VoiceStream(isInput = false, OUTPUT_CAPACITY_SAMPLES, withSession = false)
    private val routing =
        VoiceRouting(appContext) {
            input.reopenIfLost()
            speaker.reopenIfLost()
        }
    private var effects: VoiceEffects? = null

    val capture: AudioCapture =
        object : AudioCapture {
            override fun start() = startCapture()

            override fun stop() = stopCapture()

            override fun read(pcm: ShortArray): Boolean {
                requireOneFrame(pcm)
                return input.read(pcm)
            }
        }

    val output: AudioOutput =
        object : AudioOutput {
            override fun start() = startRouted(speaker)

            override fun stop() = stopRouted(speaker)

            override val bufferedSamples: Int get() = speaker.bufferedSamples

            override fun write(pcm: ShortArray): Boolean {
                requireOneFrame(pcm)
                return speaker.write(pcm)
            }
        }

    @Synchronized
    private fun startCapture() {
        check(appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            "The microphone permission (RECORD_AUDIO) is not granted"
        }
        if (input.isStarted) return
        startRouted(input)
        effects = VoiceEffects(input.sessionId)
    }

    @Synchronized
    private fun stopCapture() {
        effects?.close()
        effects = null
        stopRouted(input)
    }

    // Routing comes first, so the stream opens on the headset.
    @Synchronized
    private fun startRouted(stream: VoiceStream) {
        routing.hold(stream)
        try {
            stream.start()
        } catch (failure: IllegalStateException) {
            routing.release(stream)
            throw failure
        }
    }

    @Synchronized
    private fun stopRouted(stream: VoiceStream) {
        stream.stop()
        routing.release(stream)
    }

    @Synchronized
    override fun close() {
        stopCapture()
        stopRouted(speaker)
        input.close()
        speaker.close()
    }
}
