package app.tabletalk.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.floor

// The quiet zone ISO/IEC 18004 asks for around a QR code.
private const val QUIET_ZONE_MODULES = 4

/**
 * [text] as a square QR code, black on white with its quiet zone whatever the theme, so that
 * another phone can scan it. [description] is what a screen reader says for it.
 */
@Composable
fun InviteQr(
    text: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    val modules = remember(text) { qrModules(text) }
    Canvas(modifier = modifier.aspectRatio(1f), contentDescription = description) { drawModules(modules) }
}

// One matrix cell per module, quiet zone included: a requested size of 0 means no scaling.
private fun qrModules(text: String): BitMatrix =
    QRCodeWriter().encode(
        text,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(
            EncodeHintType.MARGIN to QUIET_ZONE_MODULES,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        ),
    )

private fun DrawScope.drawModules(modules: BitMatrix) {
    drawRect(Color.White)
    // Whole pixels, so no seams or grey edges appear between modules.
    val side = floor(size.minDimension / modules.width)
    val inset = floor((size.minDimension - side * modules.width) / 2)
    for (y in 0 until modules.height) {
        for (x in 0 until modules.width) {
            if (modules[x, y]) {
                drawRect(Color.Black, Offset(inset + x * side, inset + y * side), Size(side, side))
            }
        }
    }
}
