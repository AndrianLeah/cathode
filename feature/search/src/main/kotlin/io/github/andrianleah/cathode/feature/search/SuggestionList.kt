package io.github.andrianleah.cathode.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.IconButton
import io.github.andrianleah.cathode.core.designsystem.component.SuggestionRow
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.R as Symbols

/** The [suggestions] for [words], one on each of the keyboard's lines; a past search with the focus can be taken off. */
@Composable
internal fun SuggestionList(
    state: KeyboardState,
    words: String,
    suggestions: List<Suggestion>,
    onChoose: (String) -> Unit,
    onForget: (Suggestion) -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier, Arrangement.spacedBy(Space.step2)) {
    suggestions.forEachIndexed { index, suggestion ->
        val isOn by remember(state, index) { derivedStateOf { state.isOnSuggestion(index) } }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.step2)) {
            SuggestionRow(
                suggestion.text,
                typed = suggestion.typedOf(words),
                suggestion.past,
                { onChoose(suggestion.text) },
                Modifier.weight(1f, fill = false).at(Place.OnSuggestion(index), state).testTag("suggestion $index"),
            )
            if (suggestion.past && isOn) IconButton(
                Symbols.drawable.symbol_backspace,
                stringResource(R.string.search_forget, suggestion.text),
                {
                    // Before the button goes, with the focus on it.
                    state.goTo(Place.OnSuggestion(index))
                    onForget(suggestion)
                },
                Modifier.at(Place.OnForget(index), state).testTag("forget $index"),
            )
            else if (suggestion.past) Spacer(Modifier.size(Size.buttonSmall)) // The words keep their room.
        }
    }
}

private fun KeyboardState.isOnSuggestion(index: Int): Boolean = when (val place = place) {
    is Place.OnKey -> false
    is Place.OnSuggestion -> place.index == index
    is Place.OnForget -> place.index == index
}
