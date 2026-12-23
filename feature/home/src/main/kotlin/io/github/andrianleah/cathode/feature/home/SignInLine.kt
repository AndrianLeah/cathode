package io.github.andrianleah.cathode.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.ActionButton
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.feed.Above
import io.github.andrianleah.cathode.core.feed.R as Feed

/** How Home asks to sign in: for the first time, or again when the account's sign-in no longer works. */
internal enum class Invitation(val words: Int) {
    SignIn(R.string.home_sign_in),
    Again(R.string.home_sign_in_again),
}

/** The line over Home's rows that says so, with its button. */
internal fun signInLine(invitation: Invitation, onSignIn: () -> Unit) = Above(Size.buttonSmall + Space.step12) { focus ->
    SignInLine(invitation, onSignIn, focus)
}

@Composable
private fun SignInLine(invitation: Invitation, onSignIn: () -> Unit, focus: Modifier) = Row(
    Modifier.padding(start = Space.pageStart, end = Space.playerSide),
    horizontalArrangement = Arrangement.spacedBy(Space.step8),
    verticalAlignment = Alignment.CenterVertically,
) {
    ExactText(stringResource(invitation.words), Type.titleMedium, SysColor.onSurface, Modifier.weight(1f, fill = false))
    ActionButton(stringResource(Feed.string.feed_sign_in), onSignIn, focus)
}
