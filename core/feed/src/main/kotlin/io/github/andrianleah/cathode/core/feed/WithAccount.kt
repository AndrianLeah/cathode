package io.github.andrianleah.cathode.core.feed

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.model.AccountsState

/**
 * [content], for who is signed in. For anybody else [title] and [body] say what signing in would show here, and with a
 * sign-in that no longer works the page says so: either way its button goes to [onSignIn].
 */
@Composable
fun WithAccount(
    state: AccountsState,
    title: String,
    body: String,
    @DrawableRes icon: Int,
    onSignIn: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (state !is AccountsState.Known) return // For a moment, as Cathode starts.
    val account = state.current
    if (account != null && !state.expired) return content()
    Message(
        kind = MessageKind.SignedOut,
        title = if (account == null) title else stringResource(R.string.feed_sign_in_again_title),
        body = if (account == null) body else stringResource(R.string.feed_sign_in_again_body, account.name),
        action = stringResource(R.string.feed_sign_in),
        onAction = onSignIn,
        icon = icon,
    )
}
