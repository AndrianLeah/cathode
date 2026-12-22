package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.andrianleah.cathode.core.model.Feeds
import io.github.andrianleah.cathode.core.model.VideoRow
import io.reactivex.Observable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onEmpty
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.rx2.asFlow

/** The engine's pages as rows, with Shorts and anything that is not a video left out. */
class EngineFeeds internal constructor(
    private val content: () -> ContentService,
    private val session: Session,
) : Feeds {
    constructor(accounts: EngineAccounts) : this({ YouTubeServiceManager.instance().contentService }, accounts.session)

    override fun home(): Flow<List<VideoRow>> = rows(ContentService::getHomeObserve)

    override fun live(): Flow<List<VideoRow>> = rows(ContentService::getLiveObserve)

    /**
     * The engine sends a page in parts (a page, a section it fetched on its own): each is added to the rows before it.
     * The service sometimes sends a visitor who is not signed in a Home of empty sections, which the engine ends without
     * a single part: then the page is one empty list, so a screen can say so instead of waiting.
     *
     * When the service no longer takes the sign-in in use, the page is asked for once more, as anybody sees it.
     */
    private fun rows(section: (ContentService) -> Observable<List<MediaGroup>>): Flow<List<VideoRow>> =
        // Off the main thread: the first lookup starts the engine.
        flow {
            session.awaitRead()
            val service = content()
            emitAll(section(service).asFlow().map { groups -> groups.mapNotNull { it.toRow(service) } })
        }
            .runningReduce { before, part -> before + part }
            .onEmpty { emit(emptyList()) }
            .onEach { session.onAnswer() }
            .retryWhen { error, before -> before == 0L && session.putAside(error) }
            .flowOn(Dispatchers.IO)
}
