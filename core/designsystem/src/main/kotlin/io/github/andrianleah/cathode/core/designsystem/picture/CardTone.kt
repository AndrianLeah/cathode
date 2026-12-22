package io.github.andrianleah.cathode.core.designsystem.picture

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.util.lerp
import androidx.palette.graphics.Palette
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Scale
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/** How much of its picture's colour a card's tone takes. */
private const val SHARE = 0.12f

/** The tones already measured, by picture address: a card you come back to has its own at once. */
private val measured = LruCache<String, Color>(200)

/**
 * The tone of the card with the focus, whose picture is at [address]. A colour not known yet is measured once the card
 * has kept the focus for a moment, so nothing is measured for those a held key only passes; until then, and for a
 * picture without a colour, it is the surface of a container.
 */
@Composable
internal fun rememberCardTone(address: String?, measure: suspend (address: String) -> Color? = pictureColor()): State<Color> {
    var tone by remember(address) { mutableStateOf(address?.let(measured::get)) }
    LaunchedEffect(address) {
        if (tone != null || address == null) return@LaunchedEffect
        delay(KEPT)
        val found = cardTone(measure(address) ?: return@LaunchedEffect)
        measured.put(address, found)
        tone = found
    }
    return animateColorAsState(tone ?: SysColor.surfaceContainer, Springs.defaultEffects(), label = "card tone")
}

/** Longer than a held key stays on a card, and shorter than the card takes to grow. */
private val KEPT = 150.milliseconds

/**
 * Measures the colour of the picture at an address, decoded once more as the card has it but where it can be read: the
 * one on screen is in the GPU's memory, and copying it from there would hold up all drawing.
 */
@Composable
private fun pictureColor(): suspend (address: String) -> Color? {
    val context = LocalContext.current
    val density = LocalDensity.current
    return { address ->
        val request = with(density) {
            ImageRequest.Builder(context).data(address).allowHardware(false).memoryCachePolicy(CachePolicy.DISABLED)
                .size(Size.cardWidthFocused.roundToPx(), Size.cardThumbnailFocused.roundToPx()).scale(Scale.FILL).build()
        }
        (SingletonImageLoader.get(context).execute(request).image as? BitmapImage)?.let { dominantColor(it.bitmap) }
    }
}

/** 12 % of a picture's colour over the card's own surface, channel by channel (Compose's own mix is in Oklab). */
fun cardTone(picture: Color): Color {
    val card = SysColor.surfaceContainerLow
    return Color(
        lerp(card.red, picture.red, SHARE), lerp(card.green, picture.green, SHARE), lerp(card.blue, picture.blue, SHARE),
    )
}

/** The colour that covers most of a picture, as Android's Palette finds it, off the main thread; null for none. */
suspend fun dominantColor(picture: Bitmap): Color? = withContext(Dispatchers.Default) {
    Palette.from(picture).generate().dominantSwatch?.let { Color(it.rgb) }
}
