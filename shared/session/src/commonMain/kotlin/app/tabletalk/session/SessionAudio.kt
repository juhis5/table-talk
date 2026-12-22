package app.tabletalk.session

import app.tabletalk.audio.AudioCapture
import app.tabletalk.audio.AudioOutput
import app.tabletalk.audio.FrameDecoder
import app.tabletalk.audio.FrameEncoder

/**
 * The platform audio one [Session] uses. The session starts and stops [capture] and [output], and
 * closes [encoder] and every decoder [newDecoder] made when it ends, so each session needs its own.
 */
class SessionAudio(
    val capture: AudioCapture,
    val output: AudioOutput,
    val encoder: FrameEncoder,
    val newDecoder: () -> FrameDecoder,
)
