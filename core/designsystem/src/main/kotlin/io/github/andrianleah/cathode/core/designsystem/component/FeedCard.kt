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
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.picture.CardPicture
import io.github.andrianleah.cathode.core.designsystem.picture.rememberCardTone
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.Video
import androidx.compose.ui.geometry.Size as Area

/** How large a video's card is: in a row, or smaller, in a grid beside a column and in every row once Compact cards is on. */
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

    /** How much higher a row stands for the wave of what was watched, if it [hasWave]. */
    fun wave(hasWave: Boolean): Dp = if (hasWave) waveHeight + Space.cardLines else 0.dp

    /** What a card keeps free below its top: itself with the focus, its title on two lines, and the wave if [hasWave]. */
    fun height(hasWave: Boolean): Dp =
        picture.grownHeight + Space.cardText + wave(hasWave) +
            withFocus.title.line * 2 + Space.cardLines + withFocus.lines.line * 2 + Space.focusInsetBottom
}

/** How large the cards are that stand in rows, as it is set: who shows Cathode gives it, around all there is. */
val LocalCardSize = compositionLocalOf { CardSize.Default }

/** How a card's words look, [inset] from the picture's sides. */
internal data class Look(
    val tag: String,
    val large: Boolean,
    val inset: Dp,
    val title: TextStyle,
    val lines: TextStyle,
    val linesColor: Color,
) {
    /** The same, each line in the middle. */
    val inTheMiddle by lazy(LazyThreadSafetyMode.NONE) { copy(title = title.inTheMiddle(), lines = lines.inTheMiddle()) }

    private fun TextStyle.inTheMiddle() = copy(textAlign = TextAlign.Center)
}

/** What the card of anything says and shows, whatever its size: another kind of card is another of these, and nothing else. */
internal class Face(
    val title: String,
    /** Under the title, each on a line of its own. */
    val lines: List<String>,
    val pictureUrl: String?,
    val badge: Badge? = null,
    val watched: Float? = null,
    /** What a channel's picture is cut to; all of its card then stands around the middle. */
    val shape: ChannelShape? = null,
)

/** [playlist] says that something is one. */
internal fun Card.face(playlist: String): Face = when (this) {
    is Video -> Face(title, listOf(channel, details), pictureUrl, badge, watched)
    is Channel -> Face(title, listOf(subscribers), pictureUrl, shape = channelShape(id))
    is Playlist -> Face(title, listOf(by, playlist), pictureUrl, count?.let(Badge::Text))
}

/** How the words of a card with this [face] look, in one of the two looks of its size. */
internal fun Look.of(face: Face): Look = if (face.shape != null) inTheMiddle else this

/**
 * A video, a channel or a playlist: its picture, its title and what else there is to say ([Face]). As [focus] goes from 0 to 1 the picture grows from its corner, the
 * card's tone comes up around it and the words give way to larger ones, which only a card with some focus has. [squeeze],
 * from 0 to 1, is how far a Compact one has given its width to the one beside it; its words are laid out for that width
 * as long as [narrowWords], which only the focus's coming to its row or leaving it may change. While a held key runs past
 * it, [passedBy], it grows without tone and larger words: they take longer to make than they show. [focus] and [squeeze] are
 * read only while drawing, and the card keeps its [size]'s width and height, so nothing is composed or measured again
 * while it moves; what grows past that is drawn over what is beside it. Its layers read the two: they must not read a
 * `derivedStateOf`.
 */
@Composable
fun FeedCard(
    card: Card,
    focus: () -> Float,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    size: CardSize = CardSize.Default,
    squeeze: () -> Float = NOT_SQUEEZED,
    narrowWords: Boolean = false,
    passedBy: () -> Boolean = NOT_PASSED_BY,
) {
    val playlist = stringResource(R.string.card_playlist)
    val face = remember(card, playlist) { card.face(playlist) }
    val spoken = (listOf(face.title) + face.lines + listOfNotNull(face.badge?.label())).filter(String::isNotBlank).joinToString()
    val growing by rememberGrowing(focus, passedBy)
    val growth = remember(size, focus, squeeze) { Growth(size.picture, focus, squeeze) }

    Box(
        modifier
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onOpen)
            .saysAll(spoken)
            .size(size.width, size.height(face.watched != null)),
    ) {
        var wordsHeight by remember { mutableIntStateOf(0) }
        if (growing) Tone(face.pictureUrl, growth, wordsHeight = { wordsHeight })
        if (face.shape != null) ShapedPicture(face, face.shape, growth) else Picture(face, growth)
        Words(face, size.atRest, growth, narrow = narrowWords)
        if (growing) {
            Words(face, size.withFocus, growth, Modifier.onSizeChanged { wordsHeight = it.height }) {
                face.watched?.let {
                    WatchedWave(it)
                    Spacer(Modifier.height(Space.cardLines))
                }
            }
        }
    }
}

private val NOT_SQUEEZED = { 0f }
private val NOT_PASSED_BY = { false }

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
private fun Picture(face: Face, growth: Growth) {
    val whole = growth.sizes
    CardPicture(face.pictureUrl, Modifier.growing(growth).testTag("picture"))
    face.watched?.let { WatchedAtRest(it, growth) }
    face.badge?.let { badge ->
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

/**
 * A channel's picture, in the middle of where the others are and as much of their height in every size of card, with its
 * initial until it is there. As it grows its [shape] turns.
 */
@Composable
private fun ShapedPicture(face: Face, shape: ChannelShape, growth: Growth) {
    fun Density.scale() = growth.height(this) * lerp(OF_HEIGHT, OF_HEIGHT_FOCUSED, growth.grown()) / Size.avatarCardFocused.toPx()
    Portrait(
        face.title,
        face.pictureUrl,
        Type.displaySmall,
        Modifier
            .free(Size.avatarCardFocused, Size.avatarCardFocused)
            .graphicsLayer {
                scaleX = scale()
                scaleY = scaleX
                translationX = (growth.width(this) - size.width * scaleX) / 2
                translationY = (growth.height(this) - size.height * scaleY) / 2
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .testTag("picture")
            .cutTo(shape, growth.grown),
        // The letter does not grow with the picture.
        letterModifier = Modifier.graphicsLayer {
            scaleX = 1 / scale()
            scaleY = scaleX
        },
    )
}

/** How much of a thumbnail's height a channel's picture takes, at rest and with the focus. */
private val OF_HEIGHT = Size.avatarCard / Size.cardThumbnail
private val OF_HEIGHT_FOCUSED = Size.avatarCardFocused / Size.cardThumbnailFocused

/** The card's words in one of their two looks; they stay under the picture while it grows. */
@Composable
private fun Words(
    face: Face,
    ofAll: Look,
    growth: Growth,
    modifier: Modifier = Modifier,
    narrow: Boolean = false,
    above: @Composable () -> Unit = {},
) {
    val look = ofAll.of(face)
    WordsUnder(growth, look.large, below = Space.cardText, Modifier.testTag(look.tag).then(modifier), look.inset, narrow) {
        above()
        if (face.title.isNotBlank()) {
            Line(face.title, "title", look.title, SysColor.onSurface, maxLines = 2)
            Spacer(Modifier.height(Space.cardLines))
        }
        face.lines.forEachIndexed { index, line -> if (line.isNotBlank()) Line(line, LINES[index], look.lines, look.linesColor) }
        // As tall as the cards beside it, which have a line more.
        if (face.shape != null) Spacer(Modifier.height(look.lines.line))
    }
}

/** What the lines under the title are called: of a video they are its channel and its details. */
private val LINES = listOf("channel", "details")

@Composable
private fun Line(text: String, tag: String, style: TextStyle, color: Color, maxLines: Int = 1) =
    ExactText(text, style, color, Modifier.fillMaxWidth().testTag(tag), maxLines)

/** What was watched, along the picture's bottom edge and inside its corners. */
@Composable
private fun WatchedAtRest(watched: Float, growth: Growth) {
    Box(
        Modifier
            .size(growth.sizes.width, growth.sizes.height)
            .faded({ 1f - growth.grown() }) {
                scaleX = growth.width(this) / growth.sizes.width.roundToPx() // As `growing` does.
                translationY = growth.height(this) - size.height
                transformOrigin = TransformOrigin(0f, 0f)
                clip = true
                shape = RoundedCornerShape(Corner.medium)
            },
        Alignment.BottomStart,
    ) { WatchedBar(watched) }
}
