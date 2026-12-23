package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import kotlinx.coroutines.CoroutineDispatcher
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

/** How the engine is asked for anything: once it is known who is signed in, and as them. */
internal class Asking(
    private val content: () -> ContentService,
    private val session: Session,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /**
     * What [answer] has from the engine. When the service no longer takes the sign-in of who is signed in, it is asked for
     * once more, as anybody sees it.
     */
    fun <T> asYou(answer: (ContentService) -> Flow<T>): Flow<T> = ask(session::ready, answer)
        .onEach { session.onAnswer() }
        .retryWhen { error, before -> before == 0L && session.putAside(error) }
        .flowOn(io)

    /**
     * What an [answer] has that leaves the account out by itself, or never leaves this TV: a sign-in that cannot be renewed,
     * as without a network, does not keep it back.
     */
    fun <T> asAnybody(answer: (ContentService) -> Flow<T>): Flow<T> = ask(session::known, answer)

    private fun <T> ask(ready: suspend () -> Unit, answer: (ContentService) -> Flow<T>): Flow<T> = flow {
        // Off the main thread: the first lookup starts the engine.
        ready()
        emitAll(answer(content()))
    }.flowOn(io)
}

/**
 * The engine sends a page in parts (a page, a section it fetched on its own): each, once it is [rows], is added to those
 * before it. The service sometimes sends a visitor who is not signed in a Home of empty sections, which the engine ends
 * without a single part: then the page is one empty list, so a screen can say so instead of waiting.
 */
internal fun <T : Card> Flow<List<MediaGroup>>.asPage(rows: (List<MediaGroup>) -> List<CardRow<T>>): Flow<List<CardRow<T>>> =
    map(rows).runningReduce { before, part -> before + part }.onEmpty { emit(emptyList()) }
