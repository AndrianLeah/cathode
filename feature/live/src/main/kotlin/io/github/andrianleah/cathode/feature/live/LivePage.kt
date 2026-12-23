package io.github.andrianleah.cathode.feature.live

import androidx.compose.runtime.Composable
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.model.Video

/** The streams that are on now. */
@Composable
internal fun LivePage(feed: FeedLoader<Video>, onOpen: (Video) -> Unit) = FeedPage(feed, onOpen)
