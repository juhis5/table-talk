package app.tabletalk.android

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.NoiseSuppressor
import android.util.Log

private const val TAG = "VoiceEffects"

/** The platform's echo canceller and noise suppressor on one capture session, where the phone has them. */
internal class VoiceEffects(
    sessionId: Int,
) : AutoCloseable {
    private val effects =
        if (sessionId <= 0) {
            // 0 is the phone's shared output session, never a microphone's.
            Log.w(TAG, "No capture session, so no echo canceller or noise suppressor")
            emptyList()
        } else {
            listOfNotNull(
                if (AcousticEchoCanceler.isAvailable()) enabled(AcousticEchoCanceler.create(sessionId)) else null,
                if (NoiseSuppressor.isAvailable()) enabled(NoiseSuppressor.create(sessionId)) else null,
            )
        }

    private fun enabled(effect: AudioEffect?): AudioEffect? {
        val isOn = effect?.setEnabled(true) == AudioEffect.SUCCESS
        if (!isOn) Log.w(TAG, "The phone refused its echo canceller or noise suppressor")
        return effect
    }

    override fun close() = effects.forEach { it.release() }

    companion object {
        /** Whether there is any effect worth allocating a session for. */
        fun areAvailable() = AcousticEchoCanceler.isAvailable() || NoiseSuppressor.isAvailable()
    }
}
