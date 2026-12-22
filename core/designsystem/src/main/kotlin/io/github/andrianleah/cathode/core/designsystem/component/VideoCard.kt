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

/** A card's width at rest, the only one its row knows of. */
val cardWidth: Dp = Size.cardWidth

/** What a card keeps free below its top: itself with the focus, its title on two lines, and the wave if [hasWave]. */
fun cardHeight(hasWave: Boolean): Dp =
    Size.cardThumbnailFocused + Space.cardText + (if (hasWave) waveHeight + Space.cardLines else 0.dp) +
        FOCUSED.title.line * 2 + Space.cardLines + FOCUSED.lines.line * 2 + Space.focusInsetBottom

/**
 * A video: its picture, title, channel and details. As [focus] goes from 0 to 1 the picture grows from its corner, the
 * card's tone comes up around it and the words give way to larger ones, which only a card with some focus has. [focus]
 * is read only while drawing, and the card keeps the size of [cardWidth] and [cardHeight], so nothing is composed or
 * measured again while it moves; what grows past that is drawn over what is beside it. Its layers read [focus]: it must
 * not read a `derivedStateOf`.
 */
@Composable
fun VideoCard(video: Video, focus: () -> Float, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val spoken = listOfNotNull(video.title, video.channel, video.details, video.badge?.label())
        .filter(String::isNotBlank).joinToString()
    val growing by rememberGrowing(focus)

    Box(
        modifier
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = spoken }
            .size(cardWidth, cardHeight(video.watched != null)),
    ) {
        // The card says it all: with a service on that reads the screen, or only the remote's keys, Android goes through
        // everything on it many times a second, and must not find each card's parts.
        Box(Modifier.matchParentSize().clearAndSetSemantics {}) {
            var wordsHeight by remember { mutableIntStateOf(0) }
            if (growing) Tone(video.pictureUrl, focus, wordsHeight = { wordsHeight })
            Picture(video, focus)
            Words(video, AT_REST, focus)
            if (growing) {
                Words(video, FOCUSED, focus, Modifier.onSizeChanged { wordsHeight = it.height }) {
                    video.watched?.let {
                        WatchedWave(it)
                        Spacer(Modifier.height(Space.cardLines))
                    }
                }
            }
        }
    }
}

/** What comes up around the card's picture and its words. */
@Composable
private fun BoxScope.Tone(picture: String?, focus: () -> Float, wordsHeight: () -> Int) {
    val tone by rememberCardTone(picture)
    Spacer(
        Modifier.matchParentSize().drawBehind {
            val grown = focus()
            val around = Space.focusInset.toPx() * grown
            val words = Space.cardText.toPx() + wordsHeight() + Space.focusInsetBottom.toPx() * grown
            drawRoundRect(
                color = tone,
                topLeft = Offset(-around, -around),
                size = Area(
                    width = PICTURE.width(this, grown) + 2 * around,
                    height = PICTURE.height(this, grown) + words + around,
                ),
                cornerRadius = CornerRadius(Corner.extraLarge.toPx()),
                alpha = grown.coerceIn(0f, 1f),
            )
        },
    )
}

/** The picture with what lies on it: how much was watched, and the badge. */
@Composable
private fun Picture(video: Video, focus: () -> Float) {
    CardPicture(video.pictureUrl, Modifier.growing(PICTURE, focus).testTag("picture"))
    video.watched?.let { WatchedAtRest(it, focus) }
    video.badge?.let { badge ->
        Box(Modifier.free(Size.cardWidthFocused, Size.cardThumbnailFocused), Alignment.BottomEnd) {
            BadgePill(
                badge,
                Modifier
                    .graphicsLayer {
                        val inset = lerp(Space.badgeInset.toPx(), Space.step5.toPx(), focus())
                        translationX = PICTURE.width(this, focus()) - inset - Size.cardWidthFocused.toPx()
                        translationY = PICTURE.height(this, focus()) - inset - Size.cardThumbnailFocused.toPx()
                    }
                    .testTag("badge"),
            )
        }
    }
}

private val PICTURE = PictureSizes(Size.cardWidth, Size.cardThumbnail, Size.cardWidthFocused, Size.cardThumbnailFocused)

/** How a card's words look, [inset] from the picture's sides. */
private class Look(
    val tag: String,
    val large: Boolean,
    val inset: Dp,
    val title: TextStyle,
    val lines: TextStyle,
    val linesColor: Color,
)

private val AT_REST = Look(
    "at rest", large = false, 0.dp, Type.titleMedium, Type.bodySmall, SysColor.onSurfaceVariant,
)
private val FOCUSED = Look(
    "with the focus", large = true, Space.focusInsetBottom,
    Type.titleMediumIncreasedEmphasized, Type.bodyMedium, CathodeColor.onCardTone,
)

/** The card's words in one of their two looks; they stay under the picture while it grows. */
@Composable
private fun Words(
    video: Video,
    look: Look,
    focus: () -> Float,
    modifier: Modifier = Modifier,
    above: @Composable () -> Unit = {},
) {
    WordsUnder(PICTURE, look.large, below = Space.cardText, focus, Modifier.testTag(look.tag).then(modifier), look.inset) {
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
private fun WatchedAtRest(watched: Float, focus: () -> Float) {
    Box(
        Modifier
            .size(Size.cardWidth, Size.cardThumbnail)
            .graphicsLayer {
                alpha = (1f - focus()).coerceIn(0f, 1f)
                scaleX = PICTURE.width(this, focus()) / size.width
                translationY = PICTURE.height(this, focus()) - size.height
                transformOrigin = TransformOrigin(0f, 0f)
                clip = true
                shape = RoundedCornerShape(Corner.medium)
            },
        Alignment.BottomStart,
    ) { WatchedBar(watched) }
}
