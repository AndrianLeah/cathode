package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.model.Card
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Has Android find the letters of [cards] of this [size] as soon as what they are of is known, on another thread. For a
 * letter that has not shown yet it goes to the font's file: done as a card is made, the page stands still until the Shield
 * has read that, for up to 0.07 s.
 */
@Composable
fun WordsAhead(cards: List<Card>, size: CardSize = CardSize.Default) {
    val measurer = rememberTextMeasurer(cacheSize = 0) // Android itself keeps what it found.
    WordsAhead(cards, size) { text, style -> measurer.measure(text, style) }
}

@Composable
internal fun WordsAhead(cards: List<Card>, size: CardSize, read: (String, TextStyle) -> Unit) {
    val known by rememberUpdatedState(cards)
    val playlist = stringResource(R.string.card_playlist)
    val currentRead by rememberUpdatedState(read)
    LaunchedEffect(size, playlist) {
        val done = mutableSetOf<Card>()
        snapshotFlow { known }.collect { all ->
            withContext(Dispatchers.Default) {
                all.filter(done::add).forEach { card ->
                    ensureActive()
                    size.words(card.face(playlist)).forEach { (text, style) -> currentRead(text, style) }
                }
            }
        }
    }
}

/** The texts of the card with this [face], each in all the styles that it is drawn in. */
private fun CardSize.words(face: Face): List<Pair<String, TextStyle>> = listOf(atRest, withFocus).flatMap { look ->
    listOf(face.title to look.title) + face.lines.map { it to look.lines }
}.filter { (text) -> text.isNotBlank() }.distinct()
