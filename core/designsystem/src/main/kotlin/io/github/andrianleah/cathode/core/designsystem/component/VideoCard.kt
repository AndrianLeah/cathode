package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.picture.CardPicture
import io.github.andrianleah.cathode.core.designsystem.picture.rememberCardTone
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Video
import androidx.compose.ui.geometry.Size as Area

/** How large a video's card is: in a row of its own, or one of three beside a column. */
enum class CardSize(internal val picture: PictureSizes, internal val atRest: Look, internal val withFocus: Look) {
    Default(
        PictureSizes(Size.cardWidth, Size.cardThumbnail, Size.cardWidthFocused, Size.cardThumbnailFocused),
        Look("at rest", large = false, 0.dp, Type.titleMedium, Type.bodySmall, SysColor.onSurfaceVariant),
        Look(
            "with the focus", large = true, Space.focusInsetBottom,
            Type.titleMediumIncreasedEmphasized, Type.bodyMedium, CathodeColor.onCardTone,
        ),
    ),
    Compact(
        PictureSizes(
            Size.cardWidthCompact, Size.cardThumbnailCompact, Size.cardWidthCompactFocused, Size.cardThumbnailCompactFocused,
            Size.cardWidthCompactSqueezed, Size.cardThumbnailCompactSqueezed,
        ),
        Look("at rest", large = false, 0.dp, Type.titleSmall, Type.bodySmall, SysColor.onSurfaceVariant),
        Look(
            "with the focus", large = true, Space.focusInsetBottom,
            Type.titleSmallIncreasedEmphasized, Type.bodySmall, CathodeColor.onCardTone,
        ),
    ),
    ;

    /** A card's width at rest, the only one its row knows of. */
    val width: Dp get() = picture.width

    /** What a card at rest takes, its title on two lines. */
    val restHeight: Dp
        get() = picture.height + Space.cardText + atRest.title.line * 2 + Space.cardLines + atRest.lines.line * 2

    /** How much wider a card is with the focus, and how much narrower beside it. */
    val growth: Dp get() = picture.grownWidth - picture.width
    val squeeze: Dp get() = picture.width - picture.squeezedWidth

    /** How much lower what is under a card stands once that has the focus, the wave with it if [hasWave]. */
    fun lower(hasWave: Boolean): Dp = picture.grownHeight - picture.height + wave(hasWave)

    /** What a card keeps free below its top: itself with the focus, its title on two lines, and the wave if [hasWave]. */
    fun height(hasWave: Boolean): Dp =
        picture.grownHeight + Space.cardText + wave(hasWave) +
            withFocus.title.line * 2 + Space.cardLines + withFocus.lines.line * 2 + Space.focusInsetBottom

    private fun wave(there: Boolean): Dp = if (there) waveHeight + Space.cardLines else 0.dp
}

/** How a card's words look, [inset] from the picture's sides. */
internal class Look(
    val tag: String,
    val large: Boolean,
    val inset: Dp,
    val title: TextStyle,
    val lines: TextStyle,
    val linesColor: Color,
)

/**
 * A video: its picture, title, channel and details. As [focus] goes from 0 to 1 the picture grows from its corner, the
 * card's tone comes up around it and the words give way to larger ones, which only a card with some focus has. [squeeze],
 * from 0 to 1, is how far a Compact one has given its width to the one beside it; its words are laid out for that width
 * as long as [narrowWords], which only the focus's coming to its row or leaving it may change. [focus] and [squeeze] are
 * read only while drawing, and the card keeps its [size]'s width and height, so nothing is composed or measured again
 * while it moves; what grows past that is drawn over what is beside it. Its layers read the two: they must not read a
 * `derivedStateOf`.
 */
@Composable
fun VideoCard(
    video: Video,
    focus: () -> Float,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    size: CardSize = CardSize.Default,
    squeeze: () -> Float = NOT_SQUEEZED,
    narrowWords: Boolean = false,
) {
    val spoken = listOfNotNull(video.title, video.channel, video.details, video.badge?.label())
        .filter(String::isNotBlank).joinToString()
    val growing by rememberGrowing(focus)
    val growth = remember(size, focus, squeeze) { Growth(size.picture, focus, squeeze) }

    Box(
        modifier
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = spoken }
            .size(size.width, size.height(video.watched != null)),
    ) {
        // The card says it all: with a service on that reads the screen, or only the remote's keys, Android goes through
        // everything on it many times a second, and must not find each card's parts.
        Box(Modifier.matchParentSize().clearAndSetSemantics {}) {
            var wordsHeight by remember { mutableIntStateOf(0) }
            if (growing) Tone(video.pictureUrl, growth, wordsHeight = { wordsHeight })
            Picture(video, growth)
            Words(video, size.atRest, growth, narrow = narrowWords)
            if (growing) {
                Words(video, size.withFocus, growth, Modifier.onSizeChanged { wordsHeight = it.height }) {
                    video.watched?.let {
                        WatchedWave(it)
                        Spacer(Modifier.height(Space.cardLines))
                    }
                }
            }
        }
    }
}

private val NOT_SQUEEZED = { 0f }

/** What comes up around the card's picture and its words. */
@Composable
private fun BoxScope.Tone(picture: String?, growth: Growth, wordsHeight: () -> Int) {
    val tone by rememberCardTone(picture)
    Spacer(
        Modifier.matchParentSize().drawBehind {
            val grown = growth.grown()
            val around = Space.focusInset.toPx() * grown
            val words = Space.cardText.toPx() + wordsHeight() + Space.focusInsetBottom.toPx() * grown
            drawRoundRect(
                color = tone,
                topLeft = Offset(-around, -around),
                size = Area(
                    width = growth.width(this) + 2 * around,
                    height = growth.height(this) + words + around,
                ),
                cornerRadius = CornerRadius(Corner.extraLarge.toPx()),
                alpha = grown.coerceIn(0f, 1f),
            )
        },
    )
}

/** The picture with what lies on it: how much was watched, and the badge. */
@Composable
private fun Picture(video: Video, growth: Growth) {
    val whole = growth.sizes
    CardPicture(video.pictureUrl, Modifier.growing(growth).testTag("picture"))
    video.watched?.let { WatchedAtRest(it, growth) }
    video.badge?.let { badge ->
        Box(Modifier.free(whole.grownWidth, whole.grownHeight), Alignment.BottomEnd) {
            BadgePill(
                badge,
                Modifier
                    .graphicsLayer {
                        val inset = lerp(Space.badgeInset.toPx(), Space.step5.toPx(), growth.grown())
                        translationX = growth.width(this) - inset - whole.grownWidth.toPx()
                        translationY = growth.height(this) - inset - whole.grownHeight.toPx()
                    }
                    .testTag("badge"),
            )
        }
    }
}

/** The card's words in one of their two looks; they stay under the picture while it grows. */
@Composable
private fun Words(
    video: Video,
    look: Look,
    growth: Growth,
    modifier: Modifier = Modifier,
    narrow: Boolean = false,
    above: @Composable () -> Unit = {},
) {
    WordsUnder(growth, look.large, below = Space.cardText, Modifier.testTag(look.tag).then(modifier), look.inset, narrow) {
        above()
        if (video.title.isNotBlank()) {
            Line(video.title, "title", look.title, SysColor.onSurface, maxLines = 2)
            Spacer(Modifier.height(Space.cardLines))
        }
        if (video.channel.isNotBlank()) Line(video.channel, "channel", look.lines, look.linesColor)
        if (video.details.isNotBlank()) Line(video.details, "details", look.lines, look.linesColor)
    }
}

@Composable
private fun Line(text: String, tag: String, style: TextStyle, color: Color, maxLines: Int = 1) =
    ExactText(text, style, color, Modifier.fillMaxWidth().testTag(tag), maxLines)

/** What was watched, along the picture's bottom edge and inside its corners. */
@Composable
private fun WatchedAtRest(watched: Float, growth: Growth) {
    Box(
        Modifier
            .size(growth.sizes.width, growth.sizes.height)
            .graphicsLayer {
                alpha = (1f - growth.grown()).coerceIn(0f, 1f)
                scaleX = growth.width(this) / size.width
                translationY = growth.height(this) - size.height
                transformOrigin = TransformOrigin(0f, 0f)
                clip = true
                shape = RoundedCornerShape(Corner.medium)
            },
        Alignment.BottomStart,
    ) { WatchedBar(watched) }
}
