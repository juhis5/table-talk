package app.tabletalk.session

import app.tabletalk.audio.AudioFormat
import app.tabletalk.audio.FrameDecoder
import app.tabletalk.jitter.AddResult
import app.tabletalk.jitter.JitterBuffer
import app.tabletalk.jitter.JitterConfig
import app.tabletalk.jitter.PlayoutResult
import app.tabletalk.jitter.SequenceLoss
import app.tabletalk.protocol.Packet
import app.tabletalk.roster.ParticipantId

private const val SAMPLES_PER_MS = AudioFormat.SAMPLE_RATE_HZ / 1000

// Starting values, not yet measured on devices (ADR 0015): 4 frames held, 12 at most.
private val JITTER = JitterConfig(targetDepthMs = 40, maxDepthMs = 120, frameDurationMs = AudioFormat.FRAME_MILLIS)

/** The other participants' voices: a jitter buffer and a decoder for each sender. */
internal class IncomingVoices(
    private val newDecoder: () -> FrameDecoder,
) {
    private class Voice(
        var decoder: FrameDecoder,
    ) {
        val buffer = JitterBuffer(JITTER)
        val loss = SequenceLoss()
        val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
    }

    private var seated = emptySet<Int>()
    private val voices = mutableMapOf<Int, Voice>()
    private val playing = mutableMapOf<Int, ShortArray>()

    /** Accepts packets only from [senderIds] from now on, and closes the decoders of everyone else. */
    fun keep(senderIds: Set<Int>) {
        seated = senderIds
        (voices.keys - senderIds).releaseEach { voices.remove(it)?.decoder?.close() }
    }

    fun add(packet: Packet) {
        val senderId = packet.header.senderId
        if (senderId !in seated) return
        val voice = voices.getOrPut(senderId) { Voice(newDecoder()) }
        val sequence = packet.header.sequenceNumber
        if (voice.buffer.add(packet) == AddResult.Restarted) {
            voice.loss.restartAt(sequence)
            voice.decoder.close()
            voice.decoder = newDecoder()
        } else {
            voice.loss.add(sequence)
        }
    }

    /** Each heard sender's stats; [outputSamples] is the audio still waiting for the speaker. */
    fun stats(outputSamples: Int): LinkStats {
        val ownDelayMs = AudioFormat.FRAME_MILLIS + outputSamples / SAMPLES_PER_MS
        return LinkStats(
            voices.map { (senderId, voice) ->
                val jitterMs = voice.buffer.depthMs
                SenderStats(ParticipantId("$senderId"), voice.loss.lossPercent, jitterMs, ownDelayMs + jitterMs)
            },
        )
    }

    /** Decodes this tick's frame of every sender that has one. The result is reused by the next call. */
    fun nextFrames(): Map<Int, ShortArray> {
        playing.clear()
        for ((senderId, voice) in voices) {
            when (val next = voice.buffer.poll()) {
                is PlayoutResult.Frame -> voice.decoder.decode(next.payload, voice.pcm)
                PlayoutResult.Missing -> voice.decoder.conceal(voice.pcm)
                PlayoutResult.Waiting -> continue
            }
            playing[senderId] = voice.pcm
        }
        return playing
    }

    fun close() = keep(emptySet())
}
