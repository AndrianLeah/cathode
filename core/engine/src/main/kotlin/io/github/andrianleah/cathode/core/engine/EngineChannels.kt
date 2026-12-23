package io.github.andrianleah.cathode.core.engine

import android.util.Log
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Channels
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.rx2.asFlow
import kotlinx.coroutines.withContext

/** What the player has done: a channel's id, and whether who is signed in subscribes to it now. */
internal val subscribedTo = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 8)

/**
 * The engine's channel pages. Its scope outlives them, so that what is asked just before leaving still arrives.
 * [who] is the id of the account in use, or null.
 */
class EngineChannels internal constructor(
    private val asking: Asking,
    private val items: () -> MediaItemService,
    private val who: Flow<String?>,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : Channels {
    constructor(accounts: EngineAccounts) : this(
        Asking({ YouTubeServiceManager.instance().contentService }, accounts.session),
        { YouTubeServiceManager.instance().mediaItemService },
        accounts.state.map { state -> (state as? AccountsState.Known)?.takeUnless { it.expired }?.current?.id },
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    )

    /** By channel, one of its own videos: a page does not say whether you subscribe, but what is known of a video does. */
    private val videos = MutableStateFlow<Map<String, String>>(emptyMap())
    private val sides = mutableMapOf<String, Side>()

    init {
        scope.launch { subscribedTo.collect { (id, now) -> sides[id]?.learn(now) } }
    }

    override fun rows(channel: Channel): Flow<List<CardRow<Card>>> = asking.asYou { service ->
        val rows = Rows(service::continueGroup) { it.toCard(channel) }
        service.getChannelObserve(channel.id).asFlow().asPage { groups -> groups.mapNotNull(rows::row) }
    }.onEach { rows ->
        val own = rows.firstNotNullOfOrNull { row -> row.cards.find { it is Video && it.channel == channel.title } } ?: return@onEach
        videos.update { it + (channel.id to own.id) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun subscribed(channel: Channel): Flow<Boolean?> = who.distinctUntilChanged().flatMapLatest { account ->
        if (account == null) return@flatMapLatest flowOf<Boolean?>(null)
        val side = sides[channel.id]?.takeIf { it.account == account } ?: Side(account, channel.id).also { sides[channel.id] = it }
        channelFlow<Boolean?> {
            launch { side.shown.collect(::send) }
            isSubscribed(channel.id, videos.mapNotNull { it[channel.id] }.first())?.let(side::learn)
        }
    }.distinctUntilChanged()

    override fun setSubscribed(channel: Channel, subscribed: Boolean) {
        sides[channel.id]?.wish?.set(subscribed)
    }

    /** What the service knows of [video] says it, when that is of [channel]; null when it does not. */
    private suspend fun isSubscribed(channel: String, video: String): Boolean? = asking
        .asYou { flow { emit(items().getMetadata(video)) } }
        .catch { Log.w("CathodeChannel", "Whether you subscribe is not known: ${it.javaClass.simpleName}") }
        .firstOrNull()?.takeIf { it.channelId == channel }?.isSubscribed

    /** How [account] stands with [channel]. */
    private inner class Side(val account: String, private val channel: String) {
        val shown = MutableStateFlow<Boolean?>(null)
        var wish: Wish<Boolean>? = null
            private set

        fun learn(subscribed: Boolean) {
            val wish = wish ?: Wish(subscribed, scope, show = { shown.value = it }, ask = { _, to -> ask(to) }).also { wish = it }
            wish.learn(subscribed)
        }

        private suspend fun ask(subscribed: Boolean) {
            withContext(io) { if (subscribed) items().subscribe(channel) else items().unsubscribe(channel) }
            changed.tryEmit(Kind.Channel)
        }
    }
}
