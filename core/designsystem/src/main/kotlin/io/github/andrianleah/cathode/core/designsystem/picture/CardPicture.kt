package io.github.andrianleah.cathode.core.designsystem.picture

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.BitmapImage
import coil3.compose.AsyncImage
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/**
 * A video's picture, decoded once at the size this is laid out in and cropped to it. Until it is there its place is a
 * plain surface; one that cannot be loaded is asked for again while the card is on the page, less and less often, so that
 * it comes by itself once the connection is back. [onShown] gets the picture, to measure its colour.
 */
@Composable
internal fun CardPicture(address: String?, onShown: (Bitmap) -> Unit, modifier: Modifier = Modifier) {
    var tries by remember(address) { mutableIntStateOf(1) }
    var failed by remember(address) { mutableStateOf(false) }
    if (failed) {
        LaunchedEffect(address, tries) {
            delay(FIRST_WAIT * (1 shl (tries - 1).coerceAtMost(DOUBLINGS)))
            failed = false
            tries++
        }
    }
    key(tries) {
        AsyncImage(
            model = address,
            contentDescription = null,
            modifier = modifier.background(SysColor.surfaceContainerHighest),
            onSuccess = { success -> (success.result.image as? BitmapImage)?.let { onShown(it.bitmap) } },
            onError = { failed = address != null },
            contentScale = ContentScale.Crop,
        )
    }
}

/** How long it waits before it asks again; twice as long each time, [DOUBLINGS] times: 16 seconds at most. */
private val FIRST_WAIT = 2.seconds
private const val DOUBLINGS = 3
