package io.github.andrianleah.cathode.feature.account

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.QrCode
import io.github.andrianleah.cathode.core.designsystem.component.Step
import io.github.andrianleah.cathode.core.designsystem.component.TextButton
import io.github.andrianleah.cathode.core.designsystem.component.WaitingLine
import io.github.andrianleah.cathode.core.designsystem.component.faded
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.feed.CouldNotRead
import io.github.andrianleah.cathode.core.model.SignInCode

/** Signing in with a phone; [onLeave] when that is done, or not wanted any more. */
@Composable
internal fun SignInPage(state: SignInState, onTryAgain: () -> Unit, onLeave: () -> Unit) {
    LaunchedEffect(state is SignInState.Done) { if (state is SignInState.Done) onLeave() }
    when (state) {
        // One place for the three, so that the code comes into the page that is already there.
        SignInState.Asking, is SignInState.Code, is SignInState.Done -> Code(state.code, onLeave)
        SignInState.Offline -> CouldNotRead(offline = true, onTryAgain, start = Space.playerSide)
        SignInState.Failed -> CouldNotRead(offline = false, onTryAgain, start = Space.playerSide)
    }
}

private val SignInState.code: SignInCode?
    get() = when (this) {
        is SignInState.Code -> code
        is SignInState.Done -> last
        else -> null
    }

/** The code and what to do with it, or, until it comes, the same page without them. */
@Composable
private fun Code(code: SignInCode?, onCancel: () -> Unit) {
    val cancel = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancel.requestFocus() }
    val there by animateFloatAsState(if (code == null) 0f else 1f, Springs.defaultEffects(), label = "code")
    val appearing = Modifier.faded({ there })

    Row(
        Modifier.fillMaxSize().padding(start = Space.pageStart, end = Space.step16 * 2),
        Arrangement.spacedBy(Space.step16),
        Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(Space.step10)) {
            ExactText(stringResource(R.string.sign_in_name), Type.headlineLargeEmphasized, SysColor.onSurface)
            Steps(code, if (code == null) appearing.clearAndSetSemantics {} else appearing)
            WaitingLine(stringResource(if (code == null) R.string.sign_in_getting_code else R.string.sign_in_waiting))
            TextButton(stringResource(R.string.account_cancel), onCancel, Modifier.focusRequester(cancel))
        }
        if (code != null) QrCode(code.link, appearing) else Spacer(Modifier.size(Size.qr))
    }
}

/** Without a [code] they take the room they will need, so that nothing around them moves when it comes. */
@Composable
private fun Steps(code: SignInCode?, modifier: Modifier) {
    Column(modifier, Arrangement.spacedBy(Space.step6)) {
        Step(1, stringResource(R.string.sign_in_step_open, code?.address.orEmpty()))
        Step(2, stringResource(R.string.sign_in_step_enter))
        ExactText(
            code?.code.orEmpty(), Type.displayLargeEmphasized, SysColor.onSurface, Modifier.padding(start = Space.step16), shrinks = true,
        )
        Step(3, stringResource(R.string.sign_in_step_choose))
    }
}
