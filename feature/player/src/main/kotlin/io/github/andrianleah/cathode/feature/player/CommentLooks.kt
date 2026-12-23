package io.github.andrianleah.cathode.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Comment

/** So much of a comment shows while another one has the focus. */
private const val LINES_AT_REST = 3

/** A comment at rest, or the one you are on: its parts laid out, and where they stand, in px from its top. */
internal class CommentLook(val name: TextLayoutResult, val text: TextLayoutResult, val textTop: Float, val height: Float)

/** A comment, laid out once for both of its looks: to go on to it only has to swap them. */
internal class LaidComment(
    val comment: Comment,
    val rest: CommentLook,
    val focused: CommentLook,
    val age: TextLayoutResult,
    val likes: TextLayoutResult,
    val replies: TextLayoutResult?,
)

/** Lays comments out. It is slow, and safe away from the main thread. */
internal class CommentSetter(private val measurer: TextMeasurer, density: Density, private val anyReplies: String) : Density by density {
    fun set(comment: Comment): LaidComment {
        val age = line(comment.age, Type.bodySmall)
        // The name gives way to the age.
        val room = (Size.pane - Space.commentText - Space.step8 - Space.step4).roundToPx() - age.size.width
        val header = Size.buttonSmall.toPx()
        val restTop = header + Space.step1.toPx()
        val rest = text(comment.text, Type.bodyMedium, LINES_AT_REST)
        val focusedTop = header + Space.step3.toPx()
        val focused = text(comment.text, Type.titleMediumIncreased, Int.MAX_VALUE)
        val more = if (comment.likes.isEmpty() && comment.replies == null) 0f else (Space.step4 + Size.iconButtonSmall).toPx()
        return LaidComment(
            comment,
            CommentLook(line(comment.author, Type.labelLarge, room), rest, restTop, restTop + rest.size.height),
            CommentLook(line(comment.author, Type.labelLargeEmphasized, room), focused, focusedTop, focusedTop + focused.size.height + more),
            age,
            likes = line(comment.likes, Type.bodyMedium),
            replies = comment.replies?.let { line(it.count.ifEmpty { anyReplies }, Type.labelLargeEmphasized) },
        )
    }

    private fun line(text: String, style: TextStyle, room: Int = Constraints.Infinity) =
        measurer.measure(text, style, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = room.coerceAtLeast(0)))

    private fun text(text: String, style: TextStyle, lines: Int) = measurer.measure(
        text, style.copy(textDirection = TextDirection.Content), TextOverflow.Ellipsis, maxLines = lines,
        constraints = Constraints.fixedWidth((Size.pane - Space.commentText).roundToPx()),
    )
}

/** Nothing it lays out is kept: the comments keep it. [anyReplies] stands where their number is not known. */
@Composable
internal fun rememberCommentSetter(anyReplies: String): CommentSetter {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    return remember(measurer, density, anyReplies) { CommentSetter(measurer, density, anyReplies) }
}
