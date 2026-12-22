package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.Lists
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.VideoRow
import io.reactivex.Observable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.rx2.asFlow
import java.text.Collator

/** What the player has changed on the service, for the pages that show it. */
internal val changed = MutableSharedFlow<Kind>(extraBufferCapacity = Kind.entries.size)

/** The engine's pages and an account's lists as rows, with Shorts and anything that is not a video left out. */
class EngineFeeds internal constructor(
    private val content: () -> ContentService,
    private val session: Session,
) : Feeds, Lists {
    constructor(accounts: EngineAccounts) : this({ YouTubeServiceManager.instance().contentService }, accounts.session)

    override fun home(): Flow<List<VideoRow>> = rows(ContentService::getHomeObserve)

    override fun live(): Flow<List<VideoRow>> = rows(ContentService::getLiveObserve)

    override val outdated: SharedFlow<Kind> = changed.asSharedFlow()

    override suspend fun channels(): List<VideoList> = asked { service -> flow { emit(service.channels()) } }.first()

    private fun ContentService.channels(): List<VideoList> {
        // Who follows nobody may get no answer here, as when it could not be read; then All tells one from the other.
        val channels = subscribedChannelsByNewContent
            ?: checkNotNull(subscriptions?.takeIf { it.mediaItems.isNullOrEmpty() }) { "The channels could not be read" }
        val (new, others) = channels.mediaItems.orEmpty().mapNotNull { it.toList(Kind.Channel, id = it.reloadPageKey) }.partition { it.hasNew }
        return (listOf(VideoList("all", Kind.All)) + new + others.sortedWith(compareBy(Collator.getInstance()) { it.title })).distinctBy { it.id }
    }

    override suspend fun library(): List<VideoList> = asked { service ->
        service.playlistsObserve.asFlow().map { first ->
            val playlists = generateSequence(first) { page -> page.takeUnless { it.nextPageKey.isNullOrBlank() }?.let(service::continueGroup) }
                .take(MOST_PAGES)
                .flatMap { it.mediaItems.orEmpty() }
                .mapNotNull { it.toList(Kind.Playlist, id = it.channelId) }
            // The service has two of the first three among the playlists, wherever they come.
            (listOf(VideoList("history", Kind.History), VideoList(WATCH_LATER, Kind.WatchLater), VideoList(LIKED, Kind.Liked)) + playlists)
                .distinctBy { it.id }
        }
    }.first()

    override fun videos(list: VideoList): Flow<List<VideoRow>> = rows { service ->
        when (list.kind) {
            Kind.All -> service.subscriptionsObserve.map(::listOf)
            Kind.Channel -> service.getGroupObserve(list.id).map(::listOf)
            Kind.History -> service.historyObserve.map(::listOf)
            Kind.WatchLater, Kind.Liked, Kind.Playlist -> service.getChannelObserve(list.id)
        }
    }.map { rows -> rows.take(1).map { it.copy(title = "") } } // The column names it already.

    /**
     * The engine sends a page in parts (a page, a section it fetched on its own): each is added to the rows before it.
     * The service sometimes sends a visitor who is not signed in a Home of empty sections, which the engine ends without
     * a single part: then the page is one empty list, so a screen can say so instead of waiting.
     */
    private fun rows(section: (ContentService) -> Observable<List<MediaGroup>>): Flow<List<VideoRow>> = asked { service ->
        section(service).asFlow()
            .map { groups -> groups.mapNotNull { it.toRow(service) } }
            .runningReduce { before, part -> before + part }
            .onEmpty { emit(emptyList()) }
    }

    /**
     * What [answer] has from the engine, once it is known who is signed in. When the service no longer takes their
     * sign-in, it is asked for once more, as anybody sees it.
     */
    private fun <T> asked(answer: (ContentService) -> Flow<T>): Flow<T> =
        // Off the main thread: the first lookup starts the engine.
        flow {
            session.awaitRead()
            emitAll(answer(content()))
        }
            .onEach { session.onAnswer() }
            .retryWhen { error, before -> before == 0L && session.putAside(error) }
            .flowOn(Dispatchers.IO)

    private companion object {
        /** As the service calls them. */
        const val WATCH_LATER = "VLWL"
        const val LIKED = "VLLL"

        /** More pages of playlists than anybody has: one that led back to itself would never end. */
        const val MOST_PAGES = 100
    }
}

/** One of the engine's lists, or null when it has no [id] to ask for its videos with. */
private fun MediaItem.toList(kind: Kind, id: String?): VideoList? =
    id?.takeIf(String::isNotBlank)?.let { VideoList(it, kind, title.orEmpty(), cardImageUrl?.takeIf(String::isNotBlank), hasNewContent()) }
