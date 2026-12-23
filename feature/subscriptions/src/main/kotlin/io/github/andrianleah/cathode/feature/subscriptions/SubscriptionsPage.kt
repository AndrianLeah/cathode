package io.github.andrianleah.cathode.feature.subscriptions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.RowPicture
import io.github.andrianleah.cathode.core.feed.EmptyText
import io.github.andrianleah.cathode.core.feed.ListLook
import io.github.andrianleah.cathode.core.feed.ListsPage
import io.github.andrianleah.cathode.core.feed.ListsState
import io.github.andrianleah.cathode.core.feed.WithAccount
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.designsystem.R as Icons

/** The channels you follow: the newest videos of all of them, with your last visit among them, or those of one. */
@Composable
internal fun SubscriptionsPage(model: SubscriptionsViewModel, onOpen: (Video) -> Unit, onSignIn: () -> Unit) {
    val account by model.account.collectAsStateWithLifecycle()
    WithAccount(
        account,
        title = stringResource(R.string.subscriptions_signed_out),
        body = stringResource(R.string.subscriptions_body),
        icon = Icons.drawable.symbol_subscriptions,
        onSignIn = onSignIn,
    ) {
        val lists by model.lists.state.collectAsStateWithLifecycle()
        val nobody = (lists as? ListsState.Lists)?.all?.size == 1
        val resources = LocalResources.current
        ListsPage(
            model.lists,
            look = { it.look(nobody) },
            onOpen = onOpen,
            sections = { list, row ->
                if (list.kind == VideoList.Kind.All) model.sinceLastVisit(row, resources::lastVisit) else listOf(row)
            },
        )
    }
}

/** How a channel stands in the column, or All of them; [nobody] is followed when All stands there alone. */
@Composable
private fun VideoList.look(nobody: Boolean): ListLook {
    val all = kind == VideoList.Kind.All
    return ListLook(
        name = if (all) stringResource(R.string.subscriptions_all) else title,
        picture = if (all) ALL else RowPicture.Person(pictureUrl),
        empty = EmptyText(
            title = stringResource(if (nobody) R.string.subscriptions_no_channels else R.string.subscriptions_no_videos),
            body = stringResource(if (all) R.string.subscriptions_body else R.string.subscriptions_no_videos_body),
            icon = Icons.drawable.symbol_subscriptions,
        ),
    )
}

private val ALL = RowPicture.Symbol(Icons.drawable.symbol_subscriptions, Icons.drawable.symbol_subscriptions_filled)
