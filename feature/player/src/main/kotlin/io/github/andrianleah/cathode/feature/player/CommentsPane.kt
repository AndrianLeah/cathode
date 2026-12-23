package io.github.andrianleah.cathode.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.KeyPace
import io.github.andrianleah.cathode.core.designsystem.component.fadingAtEnds
import io.github.andrianleah.cathode.core.designsystem.component.isDown
import io.github.andrianleah.cathode.core.designsystem.component.saysAll
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.designsystem.R as Look

/** What people write about the video. OK opens the replies to a comment in the same place, and Back closes them. */
@Composable
internal fun CommentsPane(state: CommentsState, entry: FocusRequester) {
    val list = state.list
    val of = list.of
    BackHandler(enabled = of != null) { state.back() }
    LaunchedEffect(state) { state.list.open() }
    val title = if (of == null) stringResource(R.string.player_comments) else of.repliesSaid()
    Pane(title, Modifier.testTag("comments pane")) {
        val listed by list.listed.collectAsStateWithLifecycle()
        val now = listed
        key(list) {
            when {
                now is Listed.Failed -> Says(
                    stringResource(if (of == null) R.string.player_comments_failed else R.string.player_replies_failed),
                    stringResource(R.string.player_try_again), list::open, entry,
                )
                now is Listed.Items && now.items.isEmpty() ->
                    Says(stringResource(if (of == null) R.string.player_comments_none else R.string.player_replies_none), entry = entry)
                list.isThere -> CommentColumn(list, { state.openReplies() }, Modifier.focusRequester(entry))
                else -> PaneLoading(entry)
            }
        }
    }
}

/** The service's words for how many there are, or only what they are. */
@Composable
private fun Comment.repliesSaid(): String = replies?.count?.ifEmpty { null } ?: stringResource(R.string.player_replies)

/** The remote is on all of them at once, and Up and Down say which one shows as if it had the focus. */
@Composable
private fun CommentColumn(list: CommentList, onOpen: () -> Unit, modifier: Modifier) {
    val pace = remember(list) { KeyPace() }
    val icons = CommentIcons(painterResource(Look.drawable.symbol_thumb_up), painterResource(Look.drawable.symbol_chevron_right))
    Layout(
        content = { for (index in list.shown) key(list[index].comment.id) { CommentCard(list[index], index == list.current, { list.top(index) }, icons) } },
        modifier = modifier
            .fillMaxSize()
            .testTag("comment list")
            .onKeyEvent { event ->
                val down = event.isDown(Key.DirectionDown)
                (down || event.isDown(Key.DirectionUp)).also { if (it && !pace.tooSoon(event)) list.step(down) }
            }
            .clickable(interactionSource = null, indication = null, onClick = onOpen)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .saysAll(list.on?.let { said(it) }.orEmpty())
            .clipToBounds()
            .fadingAtEnds(list::before, list::after),
    ) { measurables, room ->
        list.room = room.maxHeight.toFloat()
        val cards = measurables.map { it.measure(Constraints()) }
        layout(room.maxWidth, room.maxHeight) { cards.forEach { it.place(0, 0) } }
    }
}

@Composable
private fun said(comment: Comment): String = listOf(
    comment.author, comment.age, comment.text,
    comment.likes.ifEmpty { null }?.let { stringResource(R.string.player_likes_said, it) }.orEmpty(),
    if (comment.replies == null) "" else comment.repliesSaid(),
).filter(String::isNotEmpty).joinToString(", ")
