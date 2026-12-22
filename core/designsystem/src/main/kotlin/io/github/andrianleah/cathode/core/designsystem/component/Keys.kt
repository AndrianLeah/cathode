package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.ui.input.key.KeyEvent

/** Whether this comes from a key that is being held, and not from a new press. */
val KeyEvent.isRepeated: Boolean get() = nativeKeyEvent.repeatCount > 0
