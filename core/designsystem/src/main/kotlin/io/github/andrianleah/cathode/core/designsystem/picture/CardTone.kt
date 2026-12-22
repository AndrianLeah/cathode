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
import androidx.compose.ui.util.lerp
import androidx.palette.graphics.Palette
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** How much of its picture's colour a card's tone takes. */
private const val SHARE = 0.12f

/** The tones already measured, by picture address: a card you come back to has its own at once. */
private val measured = LruCache<String, Color>(200)

/**
 * The tone of the card whose picture is at [address]. It is measured from [picture] the first time it is [wanted], when
 * the card takes the focus, so scrolling measures nothing; until then, and for a picture without a colour, it is the
 * surface of a container.
 */
@Composable
internal fun rememberCardTone(address: String?, picture: Bitmap?, wanted: Boolean): State<Color> {
    var tone by remember(address) { mutableStateOf(address?.let(measured::get)) }
    LaunchedEffect(address, picture, wanted) {
        if (tone != null || !wanted || address == null || picture == null) return@LaunchedEffect
        val found = dominantColor(picture)?.let(::cardTone) ?: SysColor.surfaceContainer
        measured.put(address, found)
        tone = found
    }
    return animateColorAsState(tone ?: SysColor.surfaceContainer, Springs.defaultEffects(), label = "card tone")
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
    // A picture in the GPU's memory cannot be read: Palette gets a copy.
    val readable = if (picture.config == Bitmap.Config.HARDWARE) picture.copy(Bitmap.Config.ARGB_8888, false) else picture
    readable?.let { Palette.from(it).generate().dominantSwatch }?.let { Color(it.rgb) }
}
