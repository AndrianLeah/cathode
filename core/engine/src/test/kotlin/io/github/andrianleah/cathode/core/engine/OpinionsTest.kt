package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.YourSide
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@RunWith(RobolectricTestRunner::class)
class OpinionsTest {
    /** Each as the video it is about and what is asked; a test answers them in turn. */
    private val asked = mutableListOf<String>()
    private val answers = mutableListOf<CompletableDeferred<Unit>>()

    private inner class Asked(private val video: String) : YourRequests {
        override suspend fun setSubscribed(subscribed: Boolean) = ask("$video subscribed $subscribed")
        override suspend fun setOpinion(from: Opinion, to: Opinion) = ask("$video $from to $to")

        private suspend fun ask(what: String) {
            asked += what
            CompletableDeferred<Unit>().also(answers::add).await()
        }
    }

    private var shown: YourSide? = null
    private val outdated = mutableListOf<Kind>()
    private val opinions = Opinions(CoroutineScope(Dispatchers.Unconfined), show = { shown = it }, changed = outdated::add)

    private fun known(video: String = "a", subscribed: Boolean = false, opinion: Opinion = Opinion.None) =
        opinions.onKnown(video, YourSide(subscribed, opinion), Asked(video))

    private fun accept(request: Int = answers.lastIndex) = answers[request].complete(Unit)
    private fun refuse(request: Int = answers.lastIndex) = answers[request].completeExceptionally(IOException("gone"))

    @Test
    fun `nothing can be asked before the service has said how you stand`() {
        opinions.setSubscribed(true)
        opinions.setOpinion(Opinion.Liked)

        assertEquals(emptyList(), asked)
        assertEquals(null, shown)
    }

    @Test
    fun `what you do shows at once, and is asked for once`() {
        known()
        assertEquals(YourSide(false, Opinion.None), shown)

        opinions.setSubscribed(true)
        opinions.setOpinion(Opinion.Liked)
        assertEquals(YourSide(true, Opinion.Liked), shown)

        accept(0)
        accept(1)
        opinions.setOpinion(Opinion.Liked)
        assertEquals(listOf("a subscribed true", "a None to Liked"), asked)
        assertEquals(YourSide(true, Opinion.Liked), shown)
    }

    @Test
    fun `what the service does not take goes back to what it was, alone`() {
        known(opinion = Opinion.Disliked)
        opinions.setSubscribed(true)
        opinions.setOpinion(Opinion.Liked)
        accept(0)

        refuse(1)

        assertEquals(YourSide(true, Opinion.Disliked), shown)
        opinions.setOpinion(Opinion.Liked)
        assertEquals("a Disliked to Liked", asked.last())
    }

    @Test
    fun `the service hears one thing at a time, and of the last word only`() {
        known()
        opinions.setOpinion(Opinion.Liked)
        opinions.setOpinion(Opinion.None)
        opinions.setOpinion(Opinion.Disliked)
        assertEquals(listOf("a None to Liked"), asked)
        assertEquals(Opinion.Disliked, shown?.opinion)

        accept()

        assertEquals(listOf("a None to Liked", "a Liked to Disliked"), asked)
        accept()
        assertEquals(Opinion.Disliked, shown?.opinion)
    }

    @Test
    fun `a last word stands when the one before was not taken`() {
        known()
        opinions.setOpinion(Opinion.Liked)
        opinions.setOpinion(Opinion.Disliked)

        refuse()

        assertEquals(listOf("a None to Liked", "a None to Disliked"), asked)
        assertEquals(Opinion.Disliked, shown?.opinion)
    }

    @Test
    fun `what was asked for the video before is still sent, and changes nothing on this one`() {
        known()
        opinions.setOpinion(Opinion.Liked)
        opinions.setOpinion(Opinion.None)
        opinions.onNewVideo()
        shown = null
        known("b", subscribed = true)

        accept(0)
        assertEquals("a Liked to None", asked.last())
        refuse(1)

        assertEquals(YourSide(true, Opinion.None), shown)
        opinions.setSubscribed(false)
        assertEquals("b subscribed false", asked.last())
    }

    @Test
    fun `before the next video is known nothing goes to the one before`() {
        known()
        opinions.onNewVideo()

        opinions.setSubscribed(true)

        assertEquals(emptyList(), asked)
    }

    @Test
    fun `the service's word on the same video does not undo yours while that is on its way`() {
        known()
        opinions.setOpinion(Opinion.Liked)

        known()
        assertEquals(Opinion.Liked, shown?.opinion)

        accept()
        known(subscribed = true, opinion = Opinion.Liked)
        assertEquals(YourSide(true, Opinion.Liked), shown)
    }

    @Test
    fun `what the service took says which lists are old`() {
        known()
        opinions.setSubscribed(true)
        opinions.setOpinion(Opinion.Disliked)
        assertEquals(emptyList(), outdated)
        accept(0)
        accept(1)
        assertEquals(listOf(Kind.Channel), outdated) // A dislike is in no list.

        opinions.setOpinion(Opinion.Liked)
        accept()
        opinions.setOpinion(Opinion.Disliked)
        accept()
        assertEquals(listOf(Kind.Channel, Kind.Liked, Kind.Liked), outdated)

        opinions.setSubscribed(false)
        refuse()
        assertEquals(3, outdated.size)
    }

    // The engine's requests

    private val calls = mutableListOf<String>()
    private val service = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(MediaItemService::class.java)) { _, method, args ->
        calls += "${method.name} ${(args.single() as MediaItem).videoId}"
        null
    } as MediaItemService

    private fun requests(channel: String?) =
        EngineRequests(service, fake("getVideoId" to "a", "getChannelId" to channel))

    @Test
    fun `each change is one call to the engine`() = runBlocking {
        val requests = requests("lake")
        requests.setSubscribed(true)
        requests.setSubscribed(false)
        requests.setOpinion(Opinion.None, Opinion.Liked)
        requests.setOpinion(Opinion.Liked, Opinion.Disliked)
        requests.setOpinion(Opinion.Disliked, Opinion.None)
        requests.setOpinion(Opinion.Liked, Opinion.None)

        assertEquals(listOf("subscribe a", "unsubscribe a", "setLike a", "setDislike a", "removeDislike a", "removeLike a"), calls)
    }

    /** The engine would only log it, as if it had been done. */
    @Test
    fun `nobody subscribes to a channel that is not known`() {
        assertFailsWith<IllegalStateException> { runBlocking { requests(null).setSubscribed(true) } }
        assertEquals(emptyList(), calls)
    }
}
