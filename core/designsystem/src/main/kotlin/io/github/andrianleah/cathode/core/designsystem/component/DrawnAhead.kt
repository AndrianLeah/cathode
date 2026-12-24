package io.github.andrianleah.cathode.core.designsystem.component

import android.graphics.Color
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Where they stand, in px, one place after the other: on the pixels, and then as what moves does, between two of them and
 * cut by its list's edge, at its left or above. What is cut there is drawn otherwise at each of those.
 */
private val PLACES = listOf(Offset.Zero, Offset(-20.5f, 0.5f), Offset(0.5f, -20.5f))

/** How long they stay in each: until the pictures in them are read, and drawn too. */
private const val PICTURES_MS = 500L

/**
 * One of each kind of thing that the pages draw, drawn as the app starts, under the black that all of them stand on. The
 * first time that an app draws a kind of shape, picture or word Android gets a program for it ready, for up to 0.16 s on
 * the Shield, and all that moves stands still meanwhile; those it keeps from one start to the next are few, and any of
 * them may be gone. So all are asked for here, before there is anything to move. Nobody sees these, the focus does not
 * find them, and an accessibility service does not hear of them; then they are gone.
 */
@Composable
fun DrawnAhead() = DrawnAhead(KINDS)

/** Makes one of [kinds] with each frame, so that no frame waits for all of them. */
@Composable
internal fun DrawnAhead(kinds: List<@Composable () -> Unit>) {
    var made by remember { mutableIntStateOf(0) }
    var place by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { openFonts() }
    LaunchedEffect(Unit) {
        repeat(kinds.size) { withFrameNanos { made++ } }
        repeat(PLACES.size) {
            delay(PICTURES_MS)
            place++
        }
    }
    if (place == PLACES.size) return
    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                drawContent()
                // All but the last line, where nothing is: for what covers the whole screen Android leaves out all under it.
                drawRect(SysColor.background, size = size.copy(height = size.height - 1f))
            }
            .focusProperties { canFocus = false }
            .clearAndSetSemantics { testTag = "drawn ahead" },
    ) {
        Box(
            Modifier.padding(Space.step1).clipToBounds().graphicsLayer {
                val at = PLACES[place.coerceAtMost(PLACES.lastIndex)]
                translationX = at.x
                translationY = at.y
            },
        ) { kinds.take(made).forEach { it() } }
    }
}

/** A picture as large as a card's asks to be drawn, all of one grey: it comes with the app, and has no see-through part. */
internal const val SAMPLE_PICTURE =
    "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAABAAAAAJCAIAAAC0SDtlAAAAEUlEQVR42mNIIBEwjGoYFBoAkt6iAW6TKUYAAAAASUVORK5CYII="

private val SEEN = Video("", "Title \uD83D\uDE42", "Channel", "Details", Badge.Live, watched = 0.5f, SAMPLE_PICTURE)
private val BARE = Video("", "Title", "Channel", "Details", Badge.Text("0:00"), watched = null, pictureUrl = null)
private val PERSON = Channel("", "Name", "Subscribers", SAMPLE_PICTURE)

/** Each part of the way that a card goes as it gets the focus: its corners, its words and its tone are drawn otherwise. */
private val CARDS = listOf(0f, 0.2f, 0.7f, 1f).flatMap { grown ->
    listOf<@Composable () -> Unit>(
        { FeedCard(SEEN, { grown }, onOpen = {}) },
        { FeedCard(PERSON, { grown }, onOpen = {}) },
        { FeedCard(SEEN, { grown }, onOpen = {}, size = CardSize.Compact, squeeze = { (1f - grown) / 2 }) },
    )
} + { FeedCard(BARE, { 0f }, onOpen = {}) }

/** What the rail has more of when it has come [opening] of the way: it is itself no part of this, since it holds the focus. */
@Composable
private fun OpenRail(opening: Float) = Row(Modifier.fillMaxSize().drawBehind { drawGround(Size.railExpanded, opening, opening) }) {
    Icon(painterResource(R.drawable.symbol_home_filled), contentDescription = null, Modifier.size(Size.iconRail), SysColor.onSurface)
    AvatarShape.entries.forEach { Avatar("Name", SAMPLE_PICTURE, Size.avatarRail, shape = it) }
}

/** A row whose switch turns once: on its way it is drawn otherwise than at either end. */
@Composable
private fun TurningRow() {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { on = true }
    ListRow("Name", Trailing.Switch(on), onPress = {})
}

/** So much of what fades at its ends is past them that it fades whole. */
private const val FAR = 1_000f

private val KINDS = listOf<@Composable () -> Unit>({ NewToAndroid() }) + CARDS + listOf<@Composable () -> Unit>(
    { OpenRail(1f) },
    { OpenRail(0.5f) },
    { ColumnRow("Name", RowPicture.Person(SAMPLE_PICTURE), new = true, chosen = false, onChoose = {}) },
    { ColumnRow("Name", RowPicture.Person(SAMPLE_PICTURE), new = false, chosen = true, onChoose = {}) },
    { ListRow("Name", Trailing.Value("Value"), onPress = {}, chosen = true) },
    { ListRow("Name", Trailing.Switch(false), onPress = {}) },
    { TurningRow() },
    { HomePreview(cards = 3, Modifier.testTag("small Home")) },
    { LoadingShape() },
    { AccountCard("Name", "Address", SAMPLE_PICTURE, inUse = true, busy = false, onChoose = {}) },
    { ListeningSign { 0.5f } },
    { Key(KeyFace.Voice, "Name", onPress = {}) },
    { SuggestionRow("Title", typed = 2, past = true, onChoose = {}) },
    { ChannelButton(PERSON, onClick = {}) },
    { Box(Modifier.size(Space.step16).fadingAtEnds(before = { FAR }, after = { FAR })) },
)

/** Ways to mix two pictures, none of which leaves only one of them. */
private val MIXES = listOf(
    PorterDuff.Mode.ADD, PorterDuff.Mode.MULTIPLY, PorterDuff.Mode.SCREEN, PorterDuff.Mode.OVERLAY,
    PorterDuff.Mode.DARKEN, PorterDuff.Mode.LIGHTEN, PorterDuff.Mode.XOR, PorterDuff.Mode.SRC_ATOP,
)

/** Six ways to mix, one after the other: one in 262,144. */
internal fun newMix(): List<PorterDuff.Mode> = List(6) { MIXES.random() }

/**
 * What Android surely has to make a program for, another at each start. The first that a process has made takes 0.1 s
 * longer than those after it, and when all the kinds here are among those kept, that would be the first of a kind that is
 * not here, with the pages moving.
 */
@Composable
private fun NewToAndroid() {
    val mixed = remember {
        val shade = LinearGradient(0f, 0f, 0f, 1f, Color.BLACK, Color.WHITE, Shader.TileMode.CLAMP)
        ShaderBrush(newMix().fold<_, Shader>(shade) { mixed, mix -> ComposeShader(mixed, shade, mix) })
    }
    Box(Modifier.size(Space.step4).background(mixed))
}

/**
 * A little of each alphabet, and of the signs, that Android keeps in a font of its own: a smile, a sign with a picture and
 * a flag, Russian, Chinese, Japanese, Korean, Arabic, Hebrew, Hindi, Thai, Tamil, letters for mathematics, and signs.
 */
private const val LETTERS = "\uD83D\uDE42 \u2744\uFE0F \uD83C\uDDEE\uD83C\uDDF9 \u044F \u4E2D \u3042 \uD55C \u0645 " +
    "\u05E9 \u0928 \u0E17 \u0BA4 \uD835\uDC00 \uFF5C \u2605"

/**
 * Has [measure] open the fonts of all [LETTERS]: the first title with a letter of one waits for that, for up to 0.07 s on
 * the Shield, and the page with it.
 */
internal suspend fun openFonts(measure: (String) -> Unit = { Paint().measureText(it) }) = withContext(Dispatchers.Default) { measure(LETTERS) }
