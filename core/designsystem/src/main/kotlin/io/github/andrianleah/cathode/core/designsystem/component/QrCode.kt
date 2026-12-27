package io.github.andrianleah.cathode.core.designsystem.component

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a camera needs free around the code, in modules. */
private const val MARGIN = 4

/**
 * [text] for a phone to scan, a square of [size]: dark on light, since not every phone reads the opposite. A [compact] one
 * mixes the ways a code has of writing, which makes one with many digits smaller by a third. [onShown] is said once, when
 * the code is on the screen.
 */
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier, size: Dp = Size.qr, compact: Boolean = false, onShown: () -> Unit = {}) {
    val code by produceState<ImageBitmap?>(null, text, compact) {
        value = withContext(Dispatchers.Default) { encode(text, compact) }
    }
    val shown by rememberUpdatedState(onShown)
    LaunchedEffect(code != null) {
        if (code == null) return@LaunchedEffect
        withFrameNanos {} // The next frame: the one that has the code has been drawn.
        shown()
    }
    Spacer(
        modifier.size(size).drawBehind {
            drawRoundRect(SysColor.onSurface, cornerRadius = CornerRadius(Corner.extraLarge.toPx()))
            code?.let {
                val module = (this.size.width / (it.width + 2 * MARGIN)).toInt()
                val side = module * it.width
                val start = ((this.size.width - side) / 2).toInt()
                drawImage(it, dstOffset = IntOffset(start, start), dstSize = IntSize(side, side), filterQuality = FilterQuality.None)
            }
        },
    )
}

/** The code with a pixel for each module. Nothing covers or wears a screen, so it corrects little and its modules are large. */
private fun encode(text: String, compact: Boolean): ImageBitmap {
    val modules = Encoder.encode(text, ErrorCorrectionLevel.L, mapOf(EncodeHintType.QR_COMPACT to compact)).matrix
    val pixels = IntArray(modules.width * modules.height) {
        (if (modules.get(it % modules.width, it / modules.width) == 1.toByte()) SysColor.surface else SysColor.onSurface).toArgb()
    }
    return Bitmap.createBitmap(pixels, modules.width, modules.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}
