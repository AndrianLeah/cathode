package io.github.andrianleah.cathode.feature.account

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.AccountCard
import io.github.andrianleah.cathode.core.designsystem.component.AddAccountCard
import io.github.andrianleah.cathode.core.designsystem.component.Choice
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.Question
import io.github.andrianleah.cathode.core.designsystem.component.TextButton
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.navigation.TakeFullScreen
import kotlin.math.floor

/** The accounts of this TV: to use another one, add one or remove one. [onClose] is for OK on the one in use. */
@Composable
internal fun AccountsPage(model: AccountsViewModel, onAdd: () -> Unit, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val known = state as? AccountsState.Known ?: return
    val busy by model.busy.collectAsStateWithLifecycle()
    var asked by rememberSaveable { mutableStateOf<String?>(null) }
    val remove = remember { FocusRequester() }

    Column(Modifier.fillMaxSize().padding(start = Space.pageStart, top = Space.pageTop)) {
        ExactText(stringResource(R.string.accounts_name), Type.headlineLargeEmphasized, SysColor.onSurface)
        ExactText(
            stringResource(R.string.accounts_note), Type.bodyMedium, SysColor.onSurfaceVariant,
            Modifier.padding(top = Space.step2, bottom = Space.step6),
        )
        Cards(
            known, busy, remove, onAdd,
            onChoose = { if (it != known.current) model.choose(it) else if (busy == null) onClose() },
            onRemove = { if (busy == null) asked = it.id },
        )
    }

    known.all.find { it.id == asked }?.let { account ->
        TakeFullScreen()
        val leave: () -> Unit = {
            asked = null
            remove.requestFocus()
        }
        Question(
            title = stringResource(R.string.accounts_remove_title, account.name),
            body = stringResource(R.string.accounts_remove_body),
            first = Choice(stringResource(R.string.account_cancel), leave),
            second = Choice(stringResource(R.string.accounts_remove)) {
                leave()
                model.remove(account)
            },
            onDismiss = leave,
        )
    }
}

/** The accounts and the way to add one, in the middle of the room under the title; more than fit there scroll. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cards(
    known: AccountsState.Known,
    busy: Account?,
    remove: FocusRequester,
    onAdd: () -> Unit,
    onChoose: (Account) -> Unit,
    onRemove: (Account) -> Unit,
) {
    val count = known.all.size
    // The card you are on, by its place: when an account goes, the next one comes there.
    var on by rememberSaveable { mutableIntStateOf(known.all.indexOf(known.current).coerceAtLeast(0)) }
    var before by remember { mutableIntStateOf(count) }
    val cards = remember(count) { List(count + 1) { FocusRequester() } }
    LaunchedEffect(cards) {
        if (count in 1 until before) on = on.coerceAtMost(count - 1)
        before = count
        cards[on].requestFocus()
    }

    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
        val fits = Size.account * (count + 1) <= maxWidth - Space.playerSide
        CompositionLocalProvider(LocalBringIntoViewSpec provides WholeCards) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(end = if (fits) Space.playerSide else Size.account)) {
                known.all.forEachIndexed { index, account ->
                    key(account.id) {
                        Place(onOn = { on = index }, onRemove = { onRemove(account) }.takeIf { on == index }, remove) {
                            AccountCard(
                                account.name, account.address, account.pictureUrl,
                                inUse = account.id == known.current?.id, busy = account.id == busy?.id, { onChoose(account) },
                                Modifier.testTag("account $index").focusRequester(cards[index]),
                            )
                        }
                    }
                }
                Place(onOn = { on = count }, onRemove = null, remove) {
                    AddAccountCard(
                        stringResource(R.string.accounts_add), onAdd, Modifier.testTag("add account").focusRequester(cards[count]),
                    )
                }
            }
        }
    }
}

/** A card and the room under it, where Remove stands with [onRemove]. */
@Composable
private fun Place(onOn: () -> Unit, onRemove: (() -> Unit)?, remove: FocusRequester, card: @Composable () -> Unit) {
    Column(
        Modifier.onFocusChanged { if (it.hasFocus) onOn() },
        Arrangement.spacedBy(Space.step6),
        Alignment.CenterHorizontally,
    ) {
        card()
        if (onRemove != null) {
            TextButton(stringResource(R.string.accounts_remove), onRemove, Modifier.testTag("remove").focusRequester(remove))
        } else {
            Spacer(Modifier.height(Size.buttonSmall))
        }
    }
}

/**
 * Scrolls by whole cards, so that the first one that shows is never cut. It is asked again on every frame of the way, and
 * the card has to end in the same place each time: at the start, or as the last that fits.
 */
@OptIn(ExperimentalFoundationApi::class)
private object WholeCards : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val last = (floor(containerSize / size) - 1) * size
        return offset - offset.coerceIn(0f, last)
    }
}
