package io.github.andrianleah.cathode.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size as PxSize
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/**
 * A place the rail leads to: its name, and its icon as a line and, when it is the chosen one, filled. The one that leads
 * to your account has your picture for an icon, once you are signed in.
 */
data class RailItem(
    val label: String,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val iconFilled: Int,
    val person: RailPerson? = null,
)

/** Who is signed in, by [RailItem.label]. */
data class RailPerson(val pictureUrl: String?)

/**
 * The rail at the left of the screen, over the page. Closed, it is a column of icons that no key reaches. Open, it has
 * the focus, first on the item at [selected], and the names beside the icons; the page stays as it was under the scrim.
 * The focus leaves it only when someone asks for it elsewhere.
 */
@Composable
fun Rail(items: List<RailItem>, selected: Int, open: Boolean, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val target = if (open) 1f else 0f
    val opening = animateFloatAsState(target, Springs.defaultSpatial(), FINE, "rail")
    val showing = animateFloatAsState(target, Springs.defaultEffects(), FINE, "rail's scrim and labels")
    val requesters = remember(items.size) { List(items.size) { FocusRequester() } }
    val canFocus by rememberUpdatedState(open) // Read by the focus alone: no item is made again as the rail opens.
    LaunchedEffect(open) { if (open) requesters[selected].requestFocus() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawGround(Size.railExpanded, opening.value, showing.value) }
            .padding(start = Space.railStart, top = Space.step12)
            .keepingFocus(),
        verticalArrangement = Arrangement.spacedBy(Space.step2),
    ) {
        items.forEachIndexed { index, item ->
            Item(
                item = item,
                chosen = index == selected,
                opening = opening,
                showing = showing,
                modifier = Modifier
                    .testTag("rail item $index")
                    .focusRequester(requesters[index])
                    .focusProperties { this.canFocus = canFocus },
                onSelect = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun Item(
    item: RailItem,
    chosen: Boolean,
    opening: State<Float>,
    showing: State<Float>,
    modifier: Modifier,
    onSelect: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val white = animateFloatAsState(if (focused) 1f else 0f, Springs.fastEffects(), label = "rail item's focus")
    val content = when {
        focused -> SysColor.inverseOnSurface
        chosen -> SysColor.onPrimaryContainer
        else -> SysColor.onSurfaceVariant
    }
    Row(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .selectable(chosen, interactionSource = null, indication = null, role = Role.Tab, onClick = onSelect)
            .saysAll(item.label)
            .widthIn(max = Size.railExpanded - Space.railStart)
            .height(Size.railItem)
            .drawBehind {
                if (chosen && item.person != null) drawFrame(1f - opening.value)
                if (chosen) drawPill(SysColor.primaryContainer, opening.value, alpha = if (item.person == null) 1f else opening.value)
                if (white.value > 0f) drawPill(SysColor.inverseSurface.copy(alpha = white.value), opening.value)
            }
            .padding(start = if (item.person == null) Space.step8 else Space.step6, end = Space.step8),
        horizontalArrangement = Arrangement.spacedBy(if (item.person == null) Space.step6 else Space.step4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.person != null) {
            Avatar(item.label, item.person.pictureUrl, Size.avatarRail, shape = if (chosen) AvatarShape.Square else AvatarShape.Circle)
        } else {
            Icon(
                // Kept for as long as the rail is there: a painterResource goes as Android takes memory back, and that of
                // the item with the focus would be read from the app's file again in the first frame of the rail's opening.
                imageVector = ImageVector.vectorResource(if (chosen) item.iconFilled else item.icon),
                contentDescription = null,
                modifier = Modifier.size(Size.iconRail).testTag("icon"),
                tint = content,
            )
        }
        ExactText(
            text = item.label,
            style = if (chosen || focused) Type.titleMediumEmphasized else Type.titleMedium,
            color = content,
            modifier = Modifier.faded(showing::value).testTag("label"),
        )
    }
}

/** Closed, M3's indicator behind the icon; open, around the icon and the label. */
private fun DrawScope.drawPill(color: Color, opening: Float, alpha: Float = 1f) {
    val height = Size.railIndicatorHeight.toPx()
    val closed = Rect(Offset(0f, (size.height - height) / 2), PxSize(Size.railIndicatorWidth.toPx(), height))
    val pill = lerp(closed, Rect(Offset.Zero, size), opening)
    drawRoundRect(color, pill.topLeft, pill.size, CornerRadius(pill.height / 2), alpha = alpha.coerceIn(0f, 1f))
}

/** What says that your account is open, around your picture on the closed rail. */
private fun DrawScope.drawFrame(alpha: Float) {
    val line = Size.avatarFrame.toPx()
    val side = Size.avatarChosen.toPx() - line
    val middle = Offset(Space.step6.toPx() + Size.avatarRail.toPx() / 2, size.height / 2)
    drawRoundRect(
        SysColor.primaryContainer, middle - Offset(side / 2, side / 2), PxSize(side, side),
        CornerRadius(Corner.large.toPx() - line / 2), Stroke(line), alpha.coerceIn(0f, 1f),
    )
}
