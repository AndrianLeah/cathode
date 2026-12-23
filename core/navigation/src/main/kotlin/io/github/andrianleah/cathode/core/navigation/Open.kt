package io.github.andrianleah.cathode.core.navigation

import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoOpener

/** Opens [card]: a video in the player, a channel or a playlist on a page of its own, in the section you are in. */
fun NavController.open(card: Card, videos: VideoOpener) = when (card) {
    is Video -> videos.open(card)
    is Channel -> goOnce(ChannelRoute(card))
    is Playlist -> goOnce(PlaylistRoute(card))
}

/** Shows [channel]'s page, whatever page shows; when that is the one, there is nothing to do. */
fun NavController.show(channel: Channel) {
    val shown = currentBackStackEntry?.takeIf { it.destination.hasRoute<ChannelRoute>() }?.toRoute<ChannelRoute>()
    if (shown?.id != channel.id) navigate(ChannelRoute(channel))
}

/** Not from a page that is on its way out: a second OK, however quick, opens nothing more. */
private fun NavController.goOnce(route: Any) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) navigate(route)
}
