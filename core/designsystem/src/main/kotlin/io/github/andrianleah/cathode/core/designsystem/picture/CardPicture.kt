package io.github.andrianleah.cathode.core.designsystem.picture

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.BitmapImage
import coil3.compose.AsyncImage
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/**
 * A video's picture, decoded once at the size this is laid out in and cropped to it. Until it is there, and when it cannot
 * be loaded, its place is a plain surface. [onShown] gets the picture, to measure its colour.
 */
@Composable
internal fun CardPicture(address: String?, onShown: (Bitmap) -> Unit, modifier: Modifier = Modifier) {
    AsyncImage(
        model = address,
        contentDescription = null,
        modifier = modifier.background(SysColor.surfaceContainerHighest),
        onSuccess = { success -> (success.result.image as? BitmapImage)?.let { onShown(it.bitmap) } },
        contentScale = ContentScale.Crop,
    )
}
