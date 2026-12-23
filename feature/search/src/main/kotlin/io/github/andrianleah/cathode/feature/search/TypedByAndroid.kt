package io.github.andrianleah.cathode.feature.search

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/**
 * The headline as something that Android's own keyboard types in, for the languages that Cathode's has no letters for. It
 * opens with [words]; [onType] has all of them at each change. Enter is [onSearch], and once the keyboard is gone, [onDone].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TypedByAndroid(words: String, onType: (String) -> Unit, onSearch: (String) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val field = rememberTextFieldState(words)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    val type by rememberUpdatedState(onType)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { type(it) } }

    // It may have a key of its own to go away with; before Android 11 it does not always say that it has.
    val open = WindowInsets.isImeVisible
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(open) { if (open) opened = true else if (opened) onDone() }

    BasicTextField(
        field,
        // Its line is taller than the headline, and stands around the same middle.
        modifier
            .fillMaxWidth()
            .height(queryHeight)
            .wrapContentHeight(unbounded = true)
            .focusRequester(focus)
            // Back is heard before Android's keyboard has it, which would only go away, and leave the page as it is.
            .onInterceptKeyBeforeSoftKeyboard { event ->
                (event.key == Key.Back).also { if (it && event.type == KeyEventType.KeyUp) onDone() }
            },
        inputTransformation = { if (length > MOST_LETTERS) revertAllChanges() },
        textStyle = SIZES.first().copy(color = SysColor.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { field.text.toString().let { if (it.isBlank()) onDone() else onSearch(it) } },
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(SysColor.primary),
    )
}
