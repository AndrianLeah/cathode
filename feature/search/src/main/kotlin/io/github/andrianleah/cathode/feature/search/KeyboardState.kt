package io.github.andrianleah.cathode.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import io.github.andrianleah.cathode.core.designsystem.component.KeyPace

/** Where you are on the keyboard. */
internal sealed interface Place {
    /** On the key that has this [column], if not that one alone. */
    data class OnKey(val row: Int, val column: Int) : Place
    data class OnSuggestion(val index: Int) : Place

    /** On the button that takes a past search off the list. */
    data class OnForget(val index: Int) : Place
}

/** The middle of the letters. */
private val START = Place.OnKey(row = 1, column = 4)

/** What the keyboard shows and where you are on it, as the remote moves through its keys and the suggestions beside them. */
@Stable
internal class KeyboardState(
    private val voice: Boolean,
    letters: Letters,
    signs: Signs = Signs.Letters,
    place: Place = START,
) {
    var letters by mutableStateOf(letters)
        private set
    var signs by mutableStateOf(signs)
        private set
    var place by mutableStateOf(place)
        private set
    val keys: List<List<KeyPlace>> by derivedStateOf { keys(this.letters, this.signs, voice) }

    /** The focus is to go to [place] as soon as that is there to take it. */
    var focusOwed by mutableStateOf(false)
        private set

    /** Whether Android's focus is on the keyboard. */
    var hasFocus = false

    val pace = KeyPace()

    /** Null before they are known: what is restored may stand on one that is not there yet. */
    private var fitted: List<Suggestion>? = null
    private val suggestions get() = fitted.orEmpty()
    private val requesters = mutableMapOf<Place, FocusRequester>()

    fun requester(place: Place): FocusRequester = requesters.getOrPut(place, ::FocusRequester)

    /** The key you are on, if any. */
    val key: KeyPlace? get() = (place as? Place.OnKey)?.let(::keyAt)

    /** Gives the focus to where you are. */
    fun requestFocus() {
        focusOwed = !requester(whole(place)).requestFocus()
    }

    /** Android's focus is at [place], which something else than the remote may have led it to. */
    fun onFocused(place: Place) {
        if (whole(this.place) != place) this.place = place
        focusOwed = false
    }

    /** Takes note of the [suggestions] there are now, before they are laid out: the one you are on may be gone. */
    fun fit(suggestions: List<Suggestion>) {
        if (suggestions == fitted) return
        fitted = suggestions
        val index = when (val place = place) {
            is Place.OnKey -> return
            is Place.OnSuggestion -> place.index
            is Place.OnForget -> place.index
        }
        val now = when {
            suggestions.isEmpty() -> endOfRow(index)
            index > suggestions.lastIndex -> Place.OnSuggestion(suggestions.lastIndex)
            suggestions[index].past -> place
            else -> Place.OnSuggestion(index)
        }
        if (now == place) return
        place = now
        focusOwed = hasFocus
    }

    /** Moves by one place, with a key that may be [held]; false when that leads to the page around. */
    fun move(down: Int, right: Int, held: Boolean): Boolean {
        val to = when (val from = place) {
            is Place.OnKey -> fromKey(from, down, right)
            is Place.OnSuggestion -> fromSuggestion(from.index, down, right)
            is Place.OnForget -> if (right < 0) Place.OnSuggestion(from.index) else from
        }
        // A held key goes through the keys, or the suggestions, and no further.
        val further = to == null || to::class != place::class
        if (held && further) return true
        if (to != null && to != place) goTo(to)
        return to != null
    }

    /** Null for the page around; where it leads nowhere, the same place. */
    private fun fromKey(from: Place.OnKey, down: Int, right: Int): Place? {
        if (down != 0) return if (from.row + down > keys.lastIndex) null else from.copy(row = (from.row + down).coerceAtLeast(0))
        val columns = keyAt(from).columns
        val column = if (right < 0) columns.first - 1 else columns.last + 1
        return when {
            column < 0 -> null
            column < COLUMNS -> from.copy(column = column)
            suggestions.isEmpty() -> from
            else -> Place.OnSuggestion(from.row.coerceAtMost(suggestions.lastIndex))
        }
    }

    private fun fromSuggestion(index: Int, down: Int, right: Int): Place? = when {
        right < 0 -> endOfRow(index)
        right > 0 -> if (suggestions[index].past) Place.OnForget(index) else Place.OnSuggestion(index)
        index + down > suggestions.lastIndex -> null
        else -> Place.OnSuggestion((index + down).coerceAtLeast(0))
    }

    fun goTo(place: Place) {
        this.place = place
        requestFocus()
    }

    fun nextLetters() {
        letters = letters.next
        signs = Signs.Letters
    }

    /** Has [other] signs in place of the letters, or the letters back. */
    fun toggle(other: Signs) {
        signs = if (signs == other) Signs.Letters else other
    }

    private fun keyAt(place: Place.OnKey): KeyPlace = keys[place.row].first { place.column in it.columns }

    /** [place] as the key there has it, which may have others. */
    private fun whole(place: Place): Place = if (place is Place.OnKey) place.copy(column = keyAt(place).columns.first) else place

    companion object {
        fun saver(voice: Boolean) = listSaver<KeyboardState, Int>(
            save = { state ->
                val (kind, first, second) = when (val place = state.place) {
                    is Place.OnKey -> Triple(0, place.row, place.column)
                    is Place.OnSuggestion -> Triple(1, place.index, 0)
                    is Place.OnForget -> Triple(1, place.index, 0) // Its button is there once the focus is.
                }
                listOf(state.letters.ordinal, state.signs.ordinal, kind, first, second)
            },
            restore = { (letters, signs, kind, first, second) ->
                val place = if (kind == 0) Place.OnKey(first, second) else Place.OnSuggestion(first)
                KeyboardState(voice, Letters.entries[letters], Signs.entries[signs], place)
            },
        )

        private fun endOfRow(row: Int) = Place.OnKey(row, COLUMNS - 1)
    }
}

/** Opens on the letters of Cathode's language. [voice]: the TV has something to hear you with. */
@Composable
internal fun rememberKeyboardState(voice: Boolean): KeyboardState {
    val language = LocalConfiguration.current.locales[0].language
    return rememberSaveable(voice, language, saver = KeyboardState.saver(voice)) { KeyboardState(voice, Letters.of(language)) }
}
