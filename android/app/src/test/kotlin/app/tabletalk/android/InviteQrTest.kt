package app.tabletalk.android

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class InviteQrTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theDrawnCodeScansBackToItsText() {
        val text = "tabletalk:join?v=1&t=hotspot&ssid=AndroidShare_1234&pw=k7%23mq9x&ip=192.168.49.1&port=50000&end=1"
        lateinit var view: View
        compose.setContent {
            view = LocalView.current
            InviteQr(text, "Invite", Modifier.size(300.dp))
        }

        // On black, so the code only scans if it draws its own white background and quiet zone.
        val drawn =
            compose.runOnIdle {
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(Color.BLACK)
                    view.draw(Canvas(it))
                }
            }

        val pixels = IntArray(drawn.width * drawn.height)
        drawn.getPixels(pixels, 0, drawn.width, 0, 0, drawn.width, drawn.height)
        val scanned = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(drawn.width, drawn.height, pixels)))
        assertEquals(text, QRCodeReader().decode(scanned).text)
    }
}
