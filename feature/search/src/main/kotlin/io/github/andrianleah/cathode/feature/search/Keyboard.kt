package io.github.andrianleah.cathode.feature.search

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.Key as KeyButton
import io.github.andrianleah.cathode.core.designsystem.component.KeyFace
import io.github.andrianleah.cathode.core.designsystem.component.OK
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.feed.arrowsLeadNowhere
import io.github.andrianleah.cathode.core.designsystem.R as Symbols

/**
 * Cathode's own keyboard, with the [suggestions] for [words] beside it. It takes the focus as it comes, or is called back;
 * while it only stands [ready], out of sight, it never does. The remote moves through both; Left from the first key and Down from the last line are for the page
 * around. A real keyboard plugged into the TV types too.
 */
@Composable
internal fun Keyboard(
    state: KeyboardState,
    words: String,
    suggestions: List<Suggestion>,
    onType: (String) -> Unit,
    onErase: () -> Unit,
    onChoose: (String) -> Unit,
    onForget: (Suggestion) -> Unit,
    onAndroidKeyboard: () -> Unit,
    onVoice: () -> Unit,
    modifier: Modifier = Modifier,
    ready: Boolean = false,
) {
    state.fit(suggestions)
    LaunchedEffect(state, ready) { if (!ready) state.requestFocus() }
    if (state.focusOwed) LaunchedEffect(state.place) { state.requestFocus() }
    val hand = remember(state) { Hand(state) }
    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { state.hasFocus = it.hasFocus }
            .onPreviewKeyEvent { hand.types(it, onType, onErase, onEnter = { onChoose(words) }) }
            .onKeyEvent(hand::moves)
            .focusProperties { onEnter = { if (ready) cancelFocusChange() else state.requestFocus() } }
            .focusGroup(),
        Arrangement.spacedBy(Space.step8),
    ) {
        Keys(state) { does ->
            when (does) {
                is Does.Type -> onType(does.sign)
                Does.Space -> onType(" ")
                Does.Erase -> if (!hand.held) onErase()
                Does.Accents -> state.toggle(Signs.Accents)
                Does.Digits -> state.toggle(Signs.Digits)
                Does.NextLetters -> state.nextLetters()
                Does.AndroidKeyboard -> onAndroidKeyboard()
                Does.Voice -> onVoice()
            }
        }
        SuggestionList(state, words, suggestions, onChoose, onForget, Modifier.weight(1f))
    }
}

/** What the keys of the remote, and of a real keyboard, do on the one on the screen. */
private class Hand(private val state: KeyboardState) {
    /** Whether OK has been held since it went down. */
    var held = false
        private set

    /** Whether the last key was a real keyboard's: then its Enter is not the key you are on. */
    private var typed = false

    /** What a real keyboard types, and its Enter; and OK held on Erase, which erases ten times a second. */
    fun types(event: KeyEvent, onType: (String) -> Unit, onErase: () -> Unit, onEnter: () -> Unit): Boolean {
        val down = event.type == KeyEventType.KeyDown
        val sign = event.sign()
        val enters = typed && event.key in ENTER
        if (down) typed = sign != null || event.key == Key.Backspace || enters
        when {
            enters -> if (down && !event.isRepeated) onEnter()
            sign != null -> if (down) onType(sign)
            event.key == Key.Backspace -> if (down && !state.pace.tooSoon(event)) onErase()
            event.key in OK && down -> {
                held = event.isRepeated
                if (!held || state.key?.does != Does.Erase) return false
                if (!state.pace.tooSoon(event)) onErase()
            }
            else -> return false
        }
        return true
    }

    fun moves(event: KeyEvent): Boolean {
        val (down, right) = when (event.key) {
            Key.DirectionLeft -> 0 to -1
            Key.DirectionRight -> 0 to 1
            Key.DirectionUp -> -1 to 0
            Key.DirectionDown -> 1 to 0
            else -> return false
        }
        if (event.type != KeyEventType.KeyDown) return false
        return state.pace.tooSoon(event) || state.move(down, right, event.isRepeated)
    }
}

private val ENTER = OK - Key.DirectionCenter

/** The sign a real keyboard's key stands for, if it does. */
private fun KeyEvent.sign(): String? = utf16CodePoint.takeIf { it > 0 && !Character.isISOControl(it) }?.let { String(Character.toChars(it)) }

/** The keys, a line with each frame, first the one you are on: all 40 at once would keep the page that opens waiting. */
@Composable
private fun Keys(state: KeyboardState, onPress: (Does) -> Unit) {
    val first = remember(state) { (state.place as? Place.OnKey)?.row ?: 0 }
    var come by remember(state) { mutableIntStateOf(1) }
    LaunchedEffect(state) { while (come < LINES) withFrameNanos { come++ } }
    Column(Modifier.width(Size.key * COLUMNS + KEY_GAP * (COLUMNS - 1)), Arrangement.spacedBy(KEY_GAP)) {
        state.keys.forEachIndexed { row, keys ->
            Row(Modifier.height(Size.key), Arrangement.spacedBy(KEY_GAP)) {
                if ((row - first).mod(LINES) < come) keys.forEach { place -> key(place.columns.last) { Key(place, row, state, onPress) } }
            }
        }
    }
}

@Composable
private fun Key(place: KeyPlace, row: Int, state: KeyboardState, onPress: (Does) -> Unit) {
    val count = place.columns.count()
    KeyButton(
        place.does.face(state),
        place.does.says(state.signs),
        { onPress(place.does) },
        Modifier
            .at(Place.OnKey(row, place.columns.first), state)
            .testTag("key $row ${place.columns.first}")
            .then(if (count > 1) Modifier.width(Size.key * count + KEY_GAP * (count - 1)) else Modifier),
    )
}

private val KEY_GAP = Space.step2

/** How tall the keyboard is, whatever its signs. */
internal val keyboardHeight = Size.key * LINES + KEY_GAP * (LINES - 1)

private fun Does.face(state: KeyboardState): KeyFace = when (this) {
    is Does.Type -> KeyFace.Sign(sign)
    Does.Accents -> KeyFace.Sign(if (state.signs == Signs.Accents) state.letters.name() else "áé")
    Does.Digits -> KeyFace.Sign(if (state.signs == Signs.Digits) state.letters.name() else "123")
    Does.Space -> KeyFace.Space
    Does.Voice -> KeyFace.Voice
    Does.NextLetters -> KeyFace.Symbol(Symbols.drawable.symbol_language)
    Does.AndroidKeyboard -> KeyFace.Symbol(Symbols.drawable.symbol_keyboard)
    Does.Erase -> KeyFace.Symbol(Symbols.drawable.symbol_backspace)
}

private fun Letters.name() = if (this == Letters.Latin) "abc" else "абв"

@Composable
private fun Does.says(signs: Signs): String = when (this) {
    is Does.Type -> sign
    Does.Accents -> stringResource(if (signs == Signs.Accents) R.string.search_key_letters else R.string.search_key_accents)
    Does.Digits -> stringResource(if (signs == Signs.Digits) R.string.search_key_letters else R.string.search_key_digits)
    Does.Space -> stringResource(R.string.search_key_space)
    Does.Voice -> stringResource(R.string.search_key_voice)
    Does.NextLetters -> stringResource(R.string.search_key_next_letters)
    Does.AndroidKeyboard -> stringResource(R.string.search_key_android)
    Does.Erase -> stringResource(R.string.search_key_erase)
}

/** What stands at [place] of the keyboard, and takes the focus as the remote gets there. */
internal fun Modifier.at(place: Place, state: KeyboardState): Modifier =
    focusRequester(state.requester(place)).onFocusChanged { if (it.isFocused) state.onFocused(place) }.arrowsLeadNowhere()
