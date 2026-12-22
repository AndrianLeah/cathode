package io.github.andrianleah.cathode.core.designsystem.component

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a camera needs free around the code, in modules. */
private const val MARGIN = 4

/** [text] for a phone to scan: dark on light, since not every phone reads the opposite. */
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier) {
    val code by produceState<ImageBitmap?>(null, text) { value = withContext(Dispatchers.Default) { encode(text) } }
    Spacer(
        modifier.size(Size.qr).drawBehind {
            drawRoundRect(SysColor.onSurface, cornerRadius = CornerRadius(Corner.extraLarge.toPx()))
            code?.let {
                val module = (size.width / (it.width + 2 * MARGIN)).toInt()
                val side = module * it.width
                val start = ((size.width - side) / 2).toInt()
                drawImage(it, dstOffset = IntOffset(start, start), dstSize = IntSize(side, side), filterQuality = FilterQuality.None)
            }
        },
    )
}

/** The code with a pixel for each module. Nothing covers or wears a screen, so it corrects little and its modules are large. */
private fun encode(text: String): ImageBitmap {
    val modules = Encoder.encode(text, ErrorCorrectionLevel.L).matrix
    val pixels = IntArray(modules.width * modules.height) {
        (if (modules.get(it % modules.width, it / modules.width) == 1.toByte()) SysColor.surface else SysColor.onSurface).toArgb()
    }
    return Bitmap.createBitmap(pixels, modules.width, modules.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}
