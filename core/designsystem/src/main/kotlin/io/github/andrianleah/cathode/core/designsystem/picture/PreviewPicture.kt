package io.github.andrianleah.cathode.core.designsystem.picture

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toIntSize
import coil3.BitmapImage
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.size.Size
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.model.Preview

/**
 * The picture of a moment, one of many on a sheet that is loaded once for all of them. The last one stays until the next
 * is there; before the first, nothing is.
 */
@Composable
fun PreviewPicture(preview: Preview?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val address = preview?.sheetUrl
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    LaunchedEffect(address) {
        if (address != null && address != sheet?.address) load(context, address)?.let { sheet = Sheet(address, it) }
    }
    val last = remember { Shown() }
    val loaded = sheet ?: return
    if (preview != null && preview.sheetUrl == loaded.address) {
        last.place = preview
        last.on = loaded.picture
    }
    val place = last.place ?: return
    val on = last.on ?: return
    Canvas(modifier.clip(RoundedCornerShape(Corner.cardPicture))) {
        val part = IntSize(on.width / place.columns, on.height / place.rows)
        // Less its outermost pixels: enlarged, they would mix with those of the pictures beside it.
        drawImage(
            on,
            IntOffset(place.column * part.width + 1, place.row * part.height + 1),
            IntSize(part.width - 2, part.height - 2),
            dstSize = size.toIntSize(),
        )
    }
}

private class Sheet(val address: String, val picture: ImageBitmap)

/** What was drawn last: written and read as it is composed, and so no state. */
private class Shown {
    var place: Preview? = null
    var on: ImageBitmap? = null
}

/** A sheet, unlike a card's picture, comes alone, and is large: it goes to the graphics by itself, before it is drawn. */
private suspend fun load(context: Context, address: String): ImageBitmap? {
    val request = ImageRequest.Builder(context).data(address).size(Size.ORIGINAL).allowHardware(true).build()
    return (SingletonImageLoader.get(context).execute(request).image as? BitmapImage)?.bitmap?.asImageBitmap()
}
