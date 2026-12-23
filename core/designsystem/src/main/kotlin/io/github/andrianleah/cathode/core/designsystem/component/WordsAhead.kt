package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.andrianleah.cathode.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Has Android find the letters of [videos]' cards of this [size] as soon as the videos are known, on another thread. For a
 * letter that has not shown yet it goes to the font's file: done as a card is made, the page stands still until the Shield
 * has read that, for up to 0.07 s.
 */
@Composable
fun WordsAhead(videos: List<Video>, size: CardSize = CardSize.Default) {
    val measurer = rememberTextMeasurer(cacheSize = 0) // Android itself keeps what it found.
    WordsAhead(videos, size) { text, style -> measurer.measure(text, style) }
}

@Composable
internal fun WordsAhead(videos: List<Video>, size: CardSize, read: (String, TextStyle) -> Unit) {
    val known by rememberUpdatedState(videos)
    val currentRead by rememberUpdatedState(read)
    LaunchedEffect(size) {
        val done = mutableSetOf<Video>()
        snapshotFlow { known }.collect { all ->
            withContext(Dispatchers.Default) {
                all.filter(done::add).forEach { video ->
                    ensureActive()
                    size.words(video).forEach { (text, style) -> currentRead(text, style) }
                }
            }
        }
    }
}

/** The texts of [video]'s card, each in all the styles that the card draws it in. */
private fun CardSize.words(video: Video): List<Pair<String, TextStyle>> = listOf(atRest, withFocus).flatMap { look ->
    listOf(video.title to look.title, video.channel to look.lines, video.details to look.lines)
}.filter { (text) -> text.isNotBlank() }.distinct()
