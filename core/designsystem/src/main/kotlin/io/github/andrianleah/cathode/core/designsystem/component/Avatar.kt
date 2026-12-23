package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.picture.CardPicture
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** An avatar's outline: a square for the account in use, a cookie for a channel with new videos. */
enum class AvatarShape { Circle, Square, Cookie }

/** Someone's picture; until it is there, or without one, the first letter of their [name] on a colour of its own. */
@Composable
fun Avatar(
    name: String,
    pictureUrl: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    shape: AvatarShape = AvatarShape.Circle,
) {
    val large = size >= Size.avatarPage
    Portrait(
        name,
        pictureUrl,
        if (large) Type.displaySmall else Type.labelLargeEmphasized,
        modifier.size(size).then(
            when (shape) {
                AvatarShape.Circle -> Modifier.clip(CircleShape)
                AvatarShape.Square -> Modifier.clip(RoundedCornerShape(if (large) Corner.extraLarge else Corner.avatarChosen))
                AvatarShape.Cookie -> Modifier.cutTo({ size.toPx() / 2 }, outline = COOKIE::outline)
            },
        ),
    )
}

/** What an avatar shows, whatever its shape; [picture] is for the picture alone, and [letterModifier] for the letter. */
@Composable
internal fun Portrait(
    name: String, pictureUrl: String?, letter: TextStyle, modifier: Modifier, picture: Modifier = Modifier, letterModifier: Modifier = Modifier,
) {
    Box(modifier.clearAndSetSemantics {}.background(avatarColor(name)), Alignment.Center) {
        ExactText(initialOf(name), letter, SysColor.onSurface, letterModifier.testTag("initial"))
        if (pictureUrl != null) CardPicture(pictureUrl, picture.fillMaxSize(), ground = Color.Transparent)
    }
}

private val COLORS = with(CathodeColor) { listOf(avatar1, avatar2, avatar3, avatar4, avatar5, avatar6) }

/** The one of six colours that a name always has. */
internal fun avatarColor(name: String): Color = COLORS[name.trim().hashCode().mod(COLORS.size)]

/** The first letter or digit of a name, in capitals; none for one that has only signs. */
internal fun initialOf(name: String): String =
    name.codePoints().filter(Character::isLetterOrDigit).findFirst().run {
        if (isPresent) String(Character.toChars(Character.toUpperCase(asInt))) else ""
    }
