package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size

/** What stands on the video, and so how far black reaches into it: down from its top, or up from its bottom. */
enum class ScrimPlace(internal val height: Dp) {
    Top(Size.scrimTop),
    Controls(Size.scrimControls),
    Seeking(Size.scrimSeeking),
    UpNext(Size.scrimUpNext),
}

/** Black that fades into the video, behind the player's words. */
@Composable
fun VideoScrim(place: ScrimPlace, modifier: Modifier = Modifier) =
    Spacer(modifier.fillMaxWidth().height(place.height).background(if (place == ScrimPlace.Top) FROM_TOP else FROM_BOTTOM))

/** How dark it is at each part of its height, from the edge of the screen on; the design's stops (docs/design-system.md). */
private val FROM_TOP = fade(0f to 1f, 0.45f to 0.78f, 0.75f to 0.3f, 1f to 0f)
private val FROM_BOTTOM = fade(0f to 0f, 0.2f to 0.42f, 0.5f to 0.92f, 1f to 1f)

private fun fade(vararg stops: Pair<Float, Float>) = Brush.verticalGradient(
    *stops.map { (at, dark) -> at to CathodeColor.videoScrim.copy(alpha = dark) }.toTypedArray(),
)
