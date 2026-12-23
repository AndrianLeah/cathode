package io.github.andrianleah.cathode.core.testing

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/** What a phone reads in the QR code drawn at [place], in px of the screen; fails when it reads none. */
fun TvRule.scan(place: Rect): String {
    val screen = screen()
    val width = place.width.toInt()
    val pixels = IntArray(width * place.height.toInt()) {
        screen[place.left.toInt() + it % width, place.top.toInt() + it / width].toArgb()
    }
    return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(width, place.height.toInt(), pixels)))).text
}
