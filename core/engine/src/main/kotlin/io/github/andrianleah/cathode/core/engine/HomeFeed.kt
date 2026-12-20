package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.rx2.asFlow

/** Home's rows, as the engine gives them, with Shorts and anything that is not a video left out. */
class HomeFeed internal constructor(private val content: () -> ContentService) {
    constructor() : this({ YouTubeServiceManager.instance().contentService })

    /** Each emission is the whole Home so far; an engine error (no network, say) ends the flow with it. */
    fun rows(): Flow<List<FeedRow>> =
        // The service is looked up on collection, off the main thread: its first lookup starts the engine.
        flow { emitAll(content().homeObserve.asFlow()) }
            .map { groups -> groups.mapNotNull(::toRow) }
            .flowOn(Dispatchers.IO)

    private fun toRow(group: MediaGroup): FeedRow? {
        val videos = group.mediaItems.orEmpty().filter(::isPlayableVideo).map { item ->
            FeedVideo(item.videoId, item.title.orEmpty(), item.author.orEmpty(), item.isLive)
        }
        return if (videos.isEmpty()) null else FeedRow(group.title.orEmpty(), videos)
    }

    // Shorts are hidden in every feed (the spec).
    private fun isPlayableVideo(item: MediaItem): Boolean =
        item.type == MediaItem.TYPE_VIDEO && !item.videoId.isNullOrBlank() && !item.isShorts
}
