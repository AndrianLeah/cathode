package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.reactivex.Observable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.rx2.asFlow

/** Home's rows, as the engine gives them, with Shorts and anything that is not a video left out. */
class HomeFeed private constructor(
    private val content: () -> ContentService,
    private val section: (ContentService) -> Observable<List<MediaGroup>>,
) {
    internal constructor(content: () -> ContentService) : this(content, { it.homeObserve })
    constructor() : this(ENGINE_CONTENT)

    /**
     * Each emission is the whole Home so far: the engine sends it in parts (a page, a section it fetched on its own),
     * and each part is added to the rows before it. An engine error (no network, say) ends the flow with it. The
     * service sometimes sends a visitor who is not signed in a Home of empty sections, which the engine ends without a
     * single part: then the flow emits one empty list, so a screen can say so instead of waiting.
     */
    fun rows(): Flow<List<FeedRow>> =
        // The service is looked up on collection, off the main thread: its first lookup starts the engine.
        flow { emitAll(section(content()).asFlow()) }
            .map { groups -> groups.mapNotNull(::toRow) }
            .runningReduce { before, part -> before + part }
            .onEmpty { emit(emptyList()) }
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

    companion object {
        private val ENGINE_CONTENT = { YouTubeServiceManager.instance().contentService }

        /**
         * The service's Music section, rows like Home's. It has rows for a visitor who is not signed in, when Home may
         * have none: the smoke run reads it then, so an engine that can no longer read the service's rows still fails.
         */
        fun music(): HomeFeed = music(ENGINE_CONTENT)

        internal fun music(content: () -> ContentService): HomeFeed = HomeFeed(content) { it.musicObserve }
    }
}
