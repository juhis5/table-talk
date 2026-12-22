package app.tabletalk.android

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.tabletalk.audio.AudioFormat
import kotlin.concurrent.thread

private const val POLL_MILLIS = 2L
private const val MICROPHONE_REQUEST = 1

/** Debug builds only: plays the microphone back through the earbuds, for the device check. */
class LoopbackActivity : Activity() {
    private lateinit var audio: VoiceAudio
    private lateinit var status: TextView
    private var copying: Thread? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audio = VoiceAudio(this)
        status = TextView(this).apply { setText(R.string.loopback_stopped) }
        val layout =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                fitsSystemWindows = true
                addView(button(R.string.loopback_start, ::startLoopback))
                addView(button(R.string.loopback_stop, ::stopLoopback))
                addView(status)
            }
        setContentView(layout)
    }

    override fun onStop() {
        stopLoopback()
        super.onStop()
    }

    override fun onDestroy() {
        audio.close()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startLoopback()
        } else {
            status.setText(R.string.loopback_no_permission)
        }
    }

    private fun button(
        label: Int,
        onClick: () -> Unit,
    ) = Button(this).apply {
        setText(label)
        setOnClickListener { onClick() }
    }

    private fun startLoopback() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MICROPHONE_REQUEST)
        } else if (copying == null) {
            startCopying()
        }
    }

    private fun startCopying() {
        try {
            audio.capture.start()
            audio.output.start()
            copying = thread(name = "loopback", block = ::copyUntilInterrupted)
            status.setText(R.string.loopback_running)
        } catch (failure: IllegalStateException) {
            stopLoopback()
            status.text = failure.message
        }
    }

    private fun copyUntilInterrupted() {
        val pcm = ShortArray(AudioFormat.SAMPLES_PER_FRAME)
        try {
            while (!Thread.currentThread().isInterrupted) {
                if (audio.capture.read(pcm)) audio.output.write(pcm) else Thread.sleep(POLL_MILLIS)
            }
        } catch (_: InterruptedException) {
            // Stop was pressed during the sleep.
        }
    }

    private fun stopLoopback() {
        copying?.run {
            interrupt()
            join()
        }
        copying = null
        audio.capture.stop()
        audio.output.stop()
        status.setText(R.string.loopback_stopped)
    }
}
