package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

private val PICTURE = PictureSizes(
    Size.cardWidthCompact, Size.cardThumbnailCompact, Size.cardWidthCompactFocused, Size.cardThumbnailCompactFocused,
)

/** What a chapter takes in its strip, whichever is the current one: the width of one at rest, the height of the large one. */
val chapterWidth: Dp = Size.cardWidthCompact

/** How much wider the current one is. */
val chapterGrowth: Dp = Size.cardWidthCompactFocused - Size.cardWidthCompact
val chapterHeight: Dp = Size.cardThumbnailCompactFocused + Space.step4 +
    Type.titleSmallIncreasedEmphasized.line + Type.bodyMedium.line

/**
 * A chapter while you seek: its [picture], its name, and where it starts. As [current] goes from 0 to 1 it grows from its
 * corner, past the room it takes. [current] is read only while drawing, and must not read a `derivedStateOf`.
 */
@Composable
fun ChapterCard(
    title: String,
    startMs: Long,
    picture: @Composable (Modifier) -> Unit,
    current: () -> Float,
    modifier: Modifier = Modifier,
) {
    val start = formatTime(startMs)
    val growing by rememberGrowing(current)
    val growth = remember(current) { Growth(PICTURE, current) }
    Box(modifier.size(chapterWidth, chapterHeight).semantics { contentDescription = "$title, $start" }) {
        Box(Modifier.matchParentSize().clearAndSetSemantics {}) { // The card says it all, as a video's does.
            picture(Modifier.growing(growth))
            Words(title, start, large = false, "at rest", Type.titleSmall, Type.bodySmall, SysColor.onSurfaceVariant, growth)
            if (growing) {
                Words(title, start, large = true, "current", Type.titleSmallIncreasedEmphasized, Type.bodyMedium, SysColor.onSurface, growth)
            }
        }
    }
}

@Composable
private fun Words(
    title: String, start: String, large: Boolean, tag: String, name: TextStyle, time: TextStyle, color: Color, growth: Growth,
) = WordsUnder(growth, large, below = Space.step4, Modifier.testTag(tag)) {
    ExactText(title, name, color, Modifier.fillMaxWidth().testTag("title"))
    ExactText(start, time, color, Modifier.testTag("start"))
}
