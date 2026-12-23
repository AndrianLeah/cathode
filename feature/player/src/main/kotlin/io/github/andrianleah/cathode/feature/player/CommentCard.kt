package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import io.github.andrianleah.cathode.core.designsystem.component.Avatar
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import androidx.compose.ui.geometry.Size as Area

/** The pictures a comment has under its text, made once for all of them. */
@Immutable
internal class CommentIcons(val likes: Painter, val replies: Painter)

/**
 * A comment, at its [top]. It takes the room of the taller of its looks, so that going on to it lays out nothing, and is
 * black behind: while the one above it still grows, or shrinks, it covers what of that has no room yet.
 */
@Composable
internal fun CommentCard(laid: LaidComment, focused: Boolean, top: () -> Float, icons: CommentIcons) {
    val comment = laid.comment
    val height = with(LocalDensity.current) { maxOf(laid.focused.height, laid.rest.height).toDp() }
    Box(
        Modifier
            .size(Size.pane, height)
            .graphicsLayer { translationY = top() }
            .clearAndSetSemantics {
                testTag = "comment"
                selected = focused
            }
            .drawBehind { comment(laid, focused, icons) },
    ) { Avatar(comment.author, comment.pictureUrl, Size.avatarRail, Modifier.offset(Space.step2, Space.step2)) }
}

private fun DrawScope.comment(laid: LaidComment, focused: Boolean, icons: CommentIcons) {
    val gap = Space.step6.toPx()
    drawRect(SysColor.surface, Offset(0f, -gap), Area(size.width, size.height + gap))

    val look = if (focused) laid.focused else laid.rest
    val header = Size.buttonSmall.toPx()
    val start = Space.commentText.toPx()
    val named = look.name.size.width > 0
    val end = start + look.name.size.width
    val pill = if (named) end + Space.step8.toPx() else header
    if (focused) drawRoundRect(SysColor.inverseSurface, size = Area(pill, header), cornerRadius = CornerRadius(header / 2))
    line(look.name, if (focused) SysColor.inverseOnSurface else SysColor.onSurfaceVariant, start, header / 2)
    val age = if (focused) pill + Space.step4.toPx() else if (named) end + Space.step5.toPx() else start
    line(laid.age, SysColor.onSurfaceVariant, age, header / 2)
    drawText(look.text, if (focused) SysColor.onSurface else SysColor.onSurfaceVariant, Offset(start, look.textTop))
    if (!focused) return

    val middle = look.textTop + look.text.size.height + (Space.step4 + Size.iconButtonSmall / 2).toPx()
    var x = start
    if (laid.comment.likes.isNotEmpty()) {
        icon(icons.likes, SysColor.onSurfaceVariant, x, middle)
        x += (Size.iconButtonSmall + Space.step2).toPx()
        line(laid.likes, SysColor.onSurfaceVariant, x, middle)
        x += laid.likes.size.width + Space.step6.toPx()
    }
    laid.replies?.let {
        line(it, SysColor.onSurface, x, middle)
        icon(icons.replies, SysColor.onSurface, x + it.size.width, middle)
    }
}

private fun DrawScope.line(text: TextLayoutResult, color: Color, x: Float, middle: Float) =
    drawText(text, color, Offset(x, middle - text.size.height / 2f))

private fun DrawScope.icon(icon: Painter, color: Color, x: Float, middle: Float) {
    val side = Size.iconButtonSmall.toPx()
    translate(x, middle - side / 2) { with(icon) { draw(Area(side, side), colorFilter = ColorFilter.tint(color)) } }
}
