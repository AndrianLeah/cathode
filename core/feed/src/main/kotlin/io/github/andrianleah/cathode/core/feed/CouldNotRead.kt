package io.github.andrianleah.cathode.core.feed

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.designsystem.token.Space

/** In place of what a page could not read, because the TV is [offline] or for any other reason: why, and "Try again". */
@Composable
fun CouldNotRead(offline: Boolean, onTryAgain: () -> Unit, takesFocus: Boolean = true, start: Dp = Space.pageStart) = Message(
    kind = if (offline) MessageKind.Offline else MessageKind.Error,
    title = stringResource(if (offline) R.string.feed_offline_title else R.string.feed_error_title),
    body = stringResource(if (offline) R.string.feed_offline_body else R.string.feed_error_body),
    action = stringResource(R.string.feed_try_again),
    onAction = onTryAgain,
    takesFocus = takesFocus,
    start = start,
)
