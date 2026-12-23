package io.github.andrianleah.cathode.core.engine

import android.util.Log
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.YourSide
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** What the service can be asked to do about one video; it throws when that was not done. */
internal interface YourRequests {
    suspend fun setSubscribed(subscribed: Boolean)
    suspend fun setOpinion(from: Opinion, to: Opinion)
}

/**
 * How you stand with the video that plays, and what you do about it. It shows at once and the service hears of it after,
 * of one thing at a time and of the last word only; what the service does not take goes back to what it was. [changed]
 * hears which lists are old once it has. Called on [scope]'s one thread; the scope outlives the player, so that a like
 * just before leaving still arrives.
 */
internal class Opinions(
    private val scope: CoroutineScope,
    private val show: (YourSide) -> Unit,
    private val changed: (Kind) -> Unit,
) {
    private var current: Side? = null

    /** Another video: nothing is known of it yet. What was asked for the one before is still sent. */
    fun onNewVideo() {
        current = null
    }

    /** The service says how you stand with [video]. While yours is on its way to it, it does not know of that yet. */
    fun onKnown(video: String, side: YourSide, requests: YourRequests) {
        if (current?.run { this.video == video && isWaiting } == true) return
        current = Side(video, side, requests)
        show(side)
    }

    fun setSubscribed(subscribed: Boolean) {
        current?.subscribed?.set(subscribed)
    }

    fun setOpinion(opinion: Opinion) {
        current?.opinion?.set(opinion)
    }

    private inner class Side(val video: String, known: YourSide, requests: YourRequests) {
        val subscribed = Wish(known.subscribed) { _, to ->
            requests.setSubscribed(to)
            changed(Kind.Channel)
        }
        val opinion = Wish(known.opinion) { from, to ->
            requests.setOpinion(from, to)
            if (Opinion.Liked in listOf(from, to)) changed(Kind.Liked)
        }
        val isWaiting get() = subscribed.isWaiting || opinion.isWaiting

        /** One thing you can change: what you want, and what the service has. */
        inner class Wish<T>(private var known: T, private val ask: suspend (from: T, to: T) -> Unit) {
            private var wanted = known
            var isWaiting = false
                private set

            fun set(value: T) {
                want(value)
                if (isWaiting) return
                isWaiting = true
                scope.launch {
                    while (wanted != known) send(wanted)
                    isWaiting = false
                }
            }

            private suspend fun send(value: T) {
                try {
                    ask(known, value)
                    known = value
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("CathodePlayer", "The service did not take it: ${e.javaClass.simpleName}")
                    if (wanted == value) want(known)
                }
            }

            private fun want(value: T) {
                wanted = value
                if (current === this@Side) show(YourSide(subscribed.wanted, opinion.wanted))
            }
        }
    }
}

/** The engine's own requests about [item]. It says nothing when the service answers with an error, only without one. */
internal class EngineRequests(private val service: MediaItemService, private val item: MediaItem) : YourRequests {
    override suspend fun setSubscribed(subscribed: Boolean) = withContext(Dispatchers.IO) {
        checkNotNull(item.channelId) { "The channel is not known" }
        if (subscribed) service.subscribe(item) else service.unsubscribe(item)
    }

    override suspend fun setOpinion(from: Opinion, to: Opinion) = withContext(Dispatchers.IO) {
        when (to) {
            Opinion.Liked -> service.setLike(item)
            Opinion.Disliked -> service.setDislike(item)
            Opinion.None -> if (from == Opinion.Liked) service.removeLike(item) else service.removeDislike(item)
        }
    }
}
