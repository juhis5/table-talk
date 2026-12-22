package app.tabletalk.table

import app.tabletalk.audio.AudioCapture
import app.tabletalk.audio.AudioOutput
import app.tabletalk.audio.OpusDecoder
import app.tabletalk.audio.OpusEncoder
import app.tabletalk.session.GuestSession
import app.tabletalk.session.Session
import app.tabletalk.session.SessionAudio
import app.tabletalk.transport.DatagramLink
import app.tabletalk.transport.Invite
import app.tabletalk.transport.LinkGuestTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.newSingleThreadContext

// The audio-processing thread of ADR 0014. One for the app's lifetime, so it is never closed, and a
// new session's audio calls can't overlap the last one's.
@OptIn(ExperimentalCoroutinesApi::class, DelicateCoroutinesApi::class)
private val audioThread by lazy { newSingleThreadContext("audio-processing") }

/**
 * The session for one visit to the hotspot table that issued [invite], with libopus as the codec.
 * [name] is how the others see this phone.
 *
 * [link] must be this session's own; [capture] and [output] may share an engine with earlier
 * sessions.
 */
fun hotspotGuestSession(
    name: String,
    invite: Invite.Hotspot,
    link: DatagramLink,
    capture: AudioCapture,
    output: AudioOutput,
): Session =
    GuestSession(
        name = name,
        invite = invite,
        transport = LinkGuestTransport(link),
        audio = SessionAudio(capture, output, OpusEncoder(), ::OpusDecoder),
        scope = CoroutineScope(audioThread + SupervisorJob()),
    )
