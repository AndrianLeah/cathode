package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Pages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** The comments of the video that plays, or the replies to one of them, as you left them. */
@Stable
internal class CommentsState(
    comments: Pages<Comment>,
    private val setter: CommentSetter,
    scope: CoroutineScope,
    private val background: CoroutineContext = Dispatchers.Default,
) {
    private val scope = scope + Job(scope.coroutineContext[Job])
    private val all = CommentList(of = null, comments, setter, this.scope, background)

    var list by mutableStateOf(all)
        private set

    /** The comment whose replies these are. */
    val thread: Comment? get() = list.of

    /** Those to the comment you are on; false when it has none. */
    fun openReplies(): Boolean {
        val comment = list.on ?: return false
        val replies = comment.replies.takeIf { thread == null } ?: return false
        list = CommentList(comment, replies.pages, setter, scope, background).also { it.open() }
        return true
    }

    /** From the replies to the comment they are to; false when there are none open. */
    fun back(): Boolean {
        if (thread == null) return false
        list.close()
        list = all
        return true
    }

    fun close() = scope.cancel()
}

/** Of the video that plays: null when it has none, others with the next video. */
@Composable
internal fun rememberComments(comments: Pages<Comment>?): CommentsState? {
    val setter = rememberCommentSetter(stringResource(R.string.player_replies))
    val scope = rememberCoroutineScope()
    val state = remember(comments, setter) { comments?.let { CommentsState(it, setter, scope) } }
    DisposableEffect(state) { onDispose { state?.close() } }
    return state
}

/** So many are laid out before they show, and then as many more. */
private const val AT_ONCE = 4

/** The next page is asked for this long before the end. */
private const val AHEAD = 5

/**
 * Comments under each other, the one you are on at the top. It is larger than the others, so where each stands follows
 * from one number, how far the column has come: a step only sends that on, and what shows moves on layers of its own.
 * [of] stands over its replies, and you cannot be on it.
 */
@Stable
internal class CommentList(
    val of: Comment?, pages: Pages<Comment>, private val setter: CommentSetter, scope: CoroutineScope, private val background: CoroutineContext,
) {
    private val scope = scope + Job(scope.coroutineContext[Job])
    private val loader = PagesLoader(pages, this.scope, Comment::id)
    val listed get() = loader.state

    /** One in the column: how far down it stands when all above it have been read, and when none has. */
    private class Placed(val laid: LaidComment, val top: Float, val restTop: Float)

    private val placed = mutableStateListOf<Placed>()
    private val gap = with(setter) { Space.step6.toPx() }
    private val margin = with(setter) { Space.pageTop.toPx() }
    private val fade = with(setter) { Size.paneFade.toPx() }
    private val step = with(setter) { Type.titleMediumIncreased.lineHeight.toPx() } * LINES_A_STEP
    private val first = if (of == null) 0 else 1

    var current by mutableIntStateOf(first)
        private set

    /** How tall what shows of the column is. */
    var room by mutableFloatStateOf(0f)

    private val motion = Animatable(0f)
    private var target = 0f

    val isThere: Boolean by derivedStateOf { placed.size > first }
    val on: Comment? get() = placed.getOrNull(current)?.laid?.comment

    operator fun get(index: Int): LaidComment = placed[index].laid

    /** Asks for the first of them, also again when they had not come. */
    fun open() = loader.reload()

    fun close() = scope.cancel()

    init {
        this.scope.launch { loader.state.collect { if (it is Listed.Items) lay(it.items) } }
    }

    private suspend fun lay(comments: List<Comment>) {
        val new = comments.drop((placed.size - first).coerceAtLeast(0))
        for (some in (if (placed.isEmpty() && new.isNotEmpty()) listOfNotNull(of) + new else new).chunked(AT_ONCE)) {
            withContext(background) { some.map(setter::set) }.forEach(::place)
        }
        if (new.isNotEmpty()) loadAhead()
    }

    private fun place(laid: LaidComment) {
        val last = placed.lastIndex
        placed += if (last < 0) Placed(laid, 0f, 0f) else placed[last].run { Placed(laid, top + tall(last) + gap, restTop + this.laid.rest.height + gap) }
    }

    private fun loadAhead() {
        if (current >= placed.lastIndex - AHEAD) loader.more()
    }

    /** Goes on by one, or back; one taller than the room is read to its end first. */
    fun step(down: Boolean) {
        if (current !in placed.indices) return
        when {
            down && target < end(current) -> go((target + step).coerceAtMost(end(current)))
            down && current < placed.lastIndex -> go(start(++current))
            !down && target > start(current) -> go((target - step).coerceAtLeast(start(current)))
            !down && current > first -> go(end(--current))
        }
        if (down) loadAhead()
    }

    private fun go(to: Float) {
        target = to
        val speed = motion.velocity // Read before the new motion stops the old one, which clears it.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { motion.animateTo(to, Springs.defaultSpatial(), speed) }
    }

    /** How tall it is once it has been read; the one over its replies never is. */
    private fun tall(index: Int) = placed[index].laid.run { if (index < first) rest else focused }.height

    /** How far the column has come when you come to it from above: it is at the top, the first one where it always was. */
    private fun start(index: Int) = if (index == first) 0f else placed[index].top

    /** The same when all of it has been read, or when you come to it from below. */
    private fun end(index: Int): Float {
        val under = if (index == placed.lastIndex) margin else fade // Its last line is clear of what fades under it.
        return maxOf(start(index), placed[index].top + tall(index) + under - room)
    }

    /** The first that is still to come at the top: it grows as it does. */
    private fun coming(): Int {
        val at = placed.binarySearchBy(motion.value, fromIndex = (first + 1).coerceAtMost(placed.size)) { it.top }
        return if (at >= 0) at + 1 else -(at + 1)
    }

    /** Where one stands now, in px from the top. Only for layers: it changes with every frame of a step. */
    fun top(index: Int): Float {
        val come = motion.value
        val next = coming()
        if (index <= next) return placed[index].top - come
        val under = placed[next].top - come + height(next)
        return under + placed[index].restTop - placed[next].restTop - placed[next].laid.rest.height
    }

    private fun height(next: Int): Float {
        val from = end(next - 1)
        val grown = ((motion.value - from) / (placed[next].top - from)).coerceIn(0f, 1f)
        return lerp(placed[next].laid.rest.height, placed[next].laid.focused.height, grown)
    }

    /** Those that show, and one more either way. */
    val shown: IntRange by derivedStateOf {
        if (!isThere) return@derivedStateOf IntRange.EMPTY
        val from = minOf(coming() - 1, current)
        var to = maxOf(from, current)
        while (to < placed.lastIndex && top(to) < room) to++
        (from - 1).coerceAtLeast(0)..to
    }

    /** How much is hidden over the top, less and less as the next one comes there. */
    fun before(): Float {
        if (!isThere) return 0f
        val next = coming()
        val hidden = motion.value - if (next - 1 == first) 0f else placed[next - 1].top
        return if (next in placed.indices) minOf(hidden, placed[next].top - motion.value) else hidden
    }

    /** How much there is under the end. */
    fun after(): Float {
        if (!isThere) return 0f
        val last = placed.lastIndex
        val height = if (last == coming()) height(last) else if (last < coming()) tall(last) else placed[last].laid.rest.height
        return top(last) + height - room
    }
}
