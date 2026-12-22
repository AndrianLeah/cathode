package io.github.andrianleah.cathode.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** What stands before a name in the column. */
sealed interface RowPicture {
    /** A channel's own picture. */
    data class Person(val url: String?) : RowPicture

    /** An icon, [filled] while its videos have the focus. */
    data class Symbol(@param:DrawableRes val icon: Int, @param:DrawableRes val filled: Int) : RowPicture
}

/**
 * A channel or a list in the column at the left of a page, whose videos show beside it. [chosen]: the focus is among
 * them. [new]: it has videos you have not seen.
 */
@Composable
fun ColumnRow(
    name: String,
    picture: RowPicture,
    new: Boolean,
    chosen: Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val remote = rememberRemote()
    val spoken = if (new) stringResource(R.string.column_row_new, name) else name
    val ink = remote.content(
        when {
            chosen -> SysColor.onPrimaryContainer
            new -> SysColor.onSurface
            else -> SysColor.onSurfaceVariant
        },
    )
    Box(
        modifier
            .choice(remote, chosen, onChoose, Role.Tab)
            .semantics { contentDescription = spoken }
            .size(Size.column, Size.listRow),
    ) {
        Row(Modifier.fillMaxSize().clearAndSetSemantics {}, Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxHeight()
                    .container(
                        remote,
                        rest = if (chosen) SysColor.primaryContainer else null,
                        corner = if (chosen) Corner.large else Size.listRow / 2,
                        pressed = Corner.medium,
                    )
                    .padding(start = Space.step3, end = Space.step4),
                Arrangement.spacedBy(Space.step4),
                Alignment.CenterVertically,
            ) {
                Picture(picture, name, new, chosen, ink)
                ExactText(
                    name,
                    if (new || chosen || remote.focused) Type.titleMediumEmphasized else Type.titleMedium,
                    ink,
                    Modifier.roomAfter(Space.step4).testTag("name"),
                )
            }
            if (new) Box(Modifier.size(Size.newDot).background(SysColor.primary, CircleShape))
        }
    }
}

@Composable
private fun Picture(picture: RowPicture, name: String, new: Boolean, chosen: Boolean, ink: Color) {
    Box(Modifier.size(Size.avatarNew), Alignment.Center) {
        when (picture) {
            is RowPicture.Person ->
                if (new) Avatar(name, picture.url, Size.avatarNew, shape = AvatarShape.Cookie) else Avatar(name, picture.url, Size.avatarRail)
            is RowPicture.Symbol -> Icon(
                painterResource(if (chosen) picture.filled else picture.icon),
                contentDescription = null,
                Modifier.size(Size.iconButtonMedium).testTag("icon"),
                ink,
            )
        }
    }
}

/** Keeps [room] free after a text, as long as the text itself does not need it. */
private fun Modifier.roomAfter(room: Dp) = layout { text, constraints ->
    val placed = text.measure(constraints)
    layout((placed.width + room.roundToPx()).coerceAtMost(constraints.maxWidth), placed.height) { placed.place(0, 0) }
}
