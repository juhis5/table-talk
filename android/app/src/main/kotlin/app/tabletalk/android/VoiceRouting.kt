package app.tabletalk.android

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread

/**
 * Puts the phone in communication mode, routed to the best headset, for as long as anyone holds it,
 * and follows headsets coming and going. [onDevicesChanged] runs on a thread of its own after
 * each change, because reopening a stream can take a while.
 */
internal class VoiceRouting(
    context: Context,
    private val onDevicesChanged: () -> Unit,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val holders = mutableSetOf<Any>()
    private var usesSco = false
    private var watcher: HandlerThread? = null

    private val devices =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = follow()

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = follow()
        }

    @Synchronized
    fun hold(holder: Any) {
        val wasHeld = holders.isNotEmpty()
        holders.add(holder)
        if (wasHeld) return
        audio.mode = AudioManager.MODE_IN_COMMUNICATION
        route()
        val thread = HandlerThread("voice-routing").apply { start() }
        audio.registerAudioDeviceCallback(devices, Handler(thread.looper))
        watcher = thread
    }

    @Synchronized
    fun release(holder: Any) {
        if (!holders.remove(holder) || holders.isNotEmpty()) return
        audio.unregisterAudioDeviceCallback(devices)
        watcher?.quitSafely()
        watcher = null
        unroute()
        // Not the mode from before, which may be another app's: only NORMAL gives up our own claim.
        audio.mode = AudioManager.MODE_NORMAL
    }

    // The listener runs outside this lock: it takes the streams' locks, whose owners call hold.
    private fun follow() {
        synchronized(this) {
            if (holders.isNotEmpty()) route()
        }
        onDevicesChanged()
    }

    private fun route() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val available = audio.availableCommunicationDevices
            val type = chooseHeadsetType(available.map { it.type })
            val headset = available.firstOrNull { it.type == type }
            // A refused device leaves the platform's own routing, which still carries the voice.
            if (headset != null) audio.setCommunicationDevice(headset) else audio.clearCommunicationDevice()
        } else {
            // Before API 31 the platform routes to wired headsets itself; SCO must be asked for.
            val available = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }
            val wantsSco = chooseHeadsetType(available) == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            if (wantsSco != usesSco) setSco(wantsSco)
        }
    }

    private fun unroute() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.clearCommunicationDevice()
        } else if (usesSco) {
            setSco(false)
        }
    }

    @Suppress("DEPRECATION") // API 29-30 have no other way to route to an SCO headset.
    private fun setSco(on: Boolean) {
        if (on) audio.startBluetoothSco() else audio.stopBluetoothSco()
        audio.isBluetoothScoOn = on
        usesSco = on
    }
}
