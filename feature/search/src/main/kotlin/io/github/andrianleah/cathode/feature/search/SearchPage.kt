package io.github.andrianleah.cathode.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.Fading
import io.github.andrianleah.cathode.core.designsystem.component.isDown
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.feed.Above
import io.github.andrianleah.cathode.core.feed.EmptyText
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.feed.FeedState
import io.github.andrianleah.cathode.core.feed.RowsState
import io.github.andrianleah.cathode.core.feed.cardsTop
import io.github.andrianleah.cathode.core.feed.rememberRowsState
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.designsystem.R as Icons

/** From the page's top to what is under the headline: the keyboard, or the results. */
private val HEADLINE = queryHeight + Space.step8

/** From the screen's top to the cards of the results while you type, under the keyboard. */
private val CARDS_WHILE_TYPING = Space.pageTop + HEADLINE + keyboardHeight + Space.step14

/**
 * What you search for as the page's headline; under it the keyboard, with what the words find already there, or what was
 * found alone. A layer moves the results from one place to the other: nothing is composed on the way. Without [onVoice] the
 * TV has nothing to hear you with.
 */
@Composable
internal fun SearchPage(model: SearchModel, onOpen: (Card) -> Unit, onVoice: (() -> Unit)? = null) {
    val words by model.words.collectAsStateWithLifecycle()
    val stage by model.stage.collectAsStateWithLifecycle()
    val suggestions by model.suggestions.collectAsStateWithLifecycle()
    val found by model.found.collectAsStateWithLifecycle()
    val rows = rememberRowsState(of = found)
    val typing = stage == Stage.Typing
    val risen = animateFloatAsState(if (typing) 0f else 1f, Springs.defaultSpatial(), label = "results")

    BackHandler(enabled = !typing, onBack = model::toKeyboard)
    Box(
        Modifier.fillMaxSize().onKeyEvent { event ->
            when {
                typing && event.isDown(Key.DirectionDown) -> model.toResults()
                !typing && event.isDown(Key.DirectionUp) -> if (!event.isRepeated) model.toKeyboard()
                else -> return@onKeyEvent false
            }
            true
        },
    ) {
        found?.let { key(it) { Results(it, rows, typing, risen::value, onOpen, model::toKeyboard) } }
        Query(
            words, caret = typing,
            Modifier
                .graphicsLayer { translationY = -rows.scrolledAway() * risen.value }
                .padding(start = Space.pageStart, top = Space.pageTop, end = Space.playerSide)
                .testTag("words"),
        )
        Fading(typing, ahead = true) {
            Keyboard(
                rememberKeyboardState(voice = onVoice != null), words, suggestions,
                model::type, model::erase, model::choose, model::forget, onAndroidKeyboard = {}, onVoice,
                Modifier.padding(start = Space.pageStart, top = Space.pageTop + HEADLINE, end = Space.playerSide), ready = !typing,
            )
        }
    }
}

/** Room for the headline, which the page draws itself: it is there before anything is found. */
private val headlineRoom = Above(HEADLINE, takesFocus = false, always = true) {}

/** What was [found]; while you are [typing] only the rows, under the keyboard, and not why there are none. */
@Composable
private fun Results(
    found: Found, rows: RowsState, typing: Boolean, risen: () -> Float, onOpen: (Card) -> Unit, onChange: () -> Unit,
) {
    val state by found.feed.state.collectAsStateWithLifecycle()
    val hasRows = state is FeedState.Rows
    if (typing && !hasRows) return
    FeedPage(
        found.feed,
        onOpen,
        Modifier.graphicsLayer {
            // The first row has room for the headline over it; the others have a title there, which does not show at rest.
            val cards = Space.pageTop + if (rows.activeRow == 0) HEADLINE else cardsTop
            translationY = if (hasRows) (CARDS_WHILE_TYPING - cards).toPx() * (1 - risen()) else 0f
        },
        rows,
        headlineRoom,
        EmptyText(
            stringResource(R.string.search_nothing), stringResource(R.string.search_nothing_body), Icons.drawable.symbol_search,
            stringResource(R.string.search_nothing_change), onChange,
        ),
        resting = typing,
    )
}
