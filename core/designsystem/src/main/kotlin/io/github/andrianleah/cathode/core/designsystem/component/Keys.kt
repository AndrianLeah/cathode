package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** Whether this comes from a key that is being held, and not from a new press. */
val KeyEvent.isRepeated: Boolean get() = nativeKeyEvent.repeatCount > 0

/** The keys that say OK, on a remote or a keyboard. */
val OK: Set<Key> = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

fun KeyEvent.isDown(key: Key): Boolean = type == KeyEventType.KeyDown && this.key == key

/** A held key comes every 50 ms: one that comes this soon after the last it moved for, in ms, is one too many. */
private const val TOO_SOON_MS = 75L

/** Has a key that is held do something some ten times a second. */
class KeyPace {
    private var last = 0L

    /** Whether [event] comes too soon after the last one that did not. */
    fun tooSoon(event: KeyEvent): Boolean {
        val now = event.nativeKeyEvent.eventTime
        if (event.isRepeated && now - last < TOO_SOON_MS) return true
        last = now
        return false
    }
}
