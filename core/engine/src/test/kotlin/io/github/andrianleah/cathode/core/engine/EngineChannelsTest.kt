package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.ContentService
import com.liskovsoft.mediaserviceinterfaces.MediaItemService
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.reactivex.Observable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.lang.reflect.Proxy
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EngineChannelsTest {
    private val channel = Channel("UCslow", "Slow Timber", "412K subscribers", "picture")
    private val who = MutableStateFlow<String?>("maya")
    private val session = FakeSession()
    private var page: List<MediaGroup> = listOf(group("Videos", video("a")))
    private val more = mutableMapOf<MediaGroup, MediaGroup>()

    /** What the engine has been asked of videos and channels, in turn. */
    private val asked = mutableListOf<String>()
    private var known: (String) -> MediaItemMetadata? = { metadata("UCslow", subscribed = false) }
    private var refuses = false
    private val items = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(MediaItemService::class.java)) { _, method, args ->
        asked += "${method.name} ${args.single()}"
        if (method.name == "getMetadata") return@newProxyInstance known(args.single() as String)
        if (refuses) throw IOException("gone")
        null
    } as MediaItemService

    private val content = object : ContentService by fake<ContentService>() {
        override fun getChannelObserve(id: String?): Observable<List<MediaGroup>> = Observable.just(page).also { asked += "page $id" }
        override fun continueGroup(group: MediaGroup?): MediaGroup? = more[group]
    }

    private fun metadata(id: String?, subscribed: Boolean): MediaItemMetadata = fake("getChannelId" to id, "isSubscribed" to subscribed)

    private fun video(id: String, second: String = "371K views • 1 month ago", live: Boolean = false, shorts: Boolean = false) =
        item(id, second = second, author = "4K", live = live, shorts = shorts)

    private fun of(title: String, second: String?, id: String, type: Int, badge: String? = null): MediaItem =
        item(null, title, second, badge = badge, type = type, channel = id, picture = "picture")

    private fun test(body: suspend TestScope.(EngineChannels) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        body(EngineChannels(Asking({ content }, session, Dispatchers.Unconfined), { items }, who, backgroundScope, Dispatchers.Unconfined))
    }

    private fun TestScope.shown(channels: EngineChannels): List<Boolean?> = mutableListOf<Boolean?>().also { all ->
        channels.subscribed(channel).onEach(all::add).launchIn(backgroundScope)
    }

    @Test
    fun `its videos, playlists and other channels are rows, and Shorts, posts and its own tabs are not`() = test { channels ->
        page = listOf(
            group("Live now", video("live", "99 watching", live = true)),
            group("Shorts", video("s", shorts = true), nextPage = "1"),
            group("Playlists", of("Weeks", "4.7K views", "VLPLweeks", MediaItem.TYPE_PLAYLIST, badge = "13 videos")),
            group("Other channels", of("Blue Door", "@bluedoor • 36.8K subscribers", "UCblue", MediaItem.TYPE_CHANNEL)),
            group("Posts", of("", null, "", type = -1)),
            group(null, of("Videos", null, "UCslow", MediaItem.TYPE_CHANNEL), of("Shorts", null, "UCslow", MediaItem.TYPE_CHANNEL)),
        )

        val rows = channels.rows(channel).first()

        assertEquals(listOf("Live now" to listOf("live"), "Playlists" to listOf("VLPLweeks"), "Other channels" to listOf("UCblue")), rows.map { row -> row.title to row.cards.map { it.id } })
        assertEquals(listOf("page UCslow"), asked)
    }

    @Test
    fun `what comes after a row is of the channel too`() = test { channels ->
        page = listOf(group("Videos", video("a"), nextPage = "1").also { more[it] = group("Videos", video("b")) })

        val next = assertNotNull(channels.rows(channel).first().single().next).load()

        assertEquals("Slow Timber", (next.cards.single() as Video).channel)
    }

    @Test
    fun `an empty page is one empty list`() = test { channels ->
        page = emptyList()

        assertEquals(listOf(emptyList()), channels.rows(channel).toList())
    }

    @Test
    fun `whether you follow it is read once, from its first video`() = test { channels ->
        page = listOf(group("Featured", video("other", "Quiet Hours • 177K views • 7 days ago"), video("a"), video("b")))
        known = { metadata("UCslow", subscribed = true) }
        val shown = shown(channels)
        assertEquals(listOf<Boolean?>(null), shown)

        channels.rows(channel).first()
        channels.rows(channel).first()

        assertEquals(listOf(null, true), shown)
        assertEquals(listOf("getMetadata a"), asked.filterNot { it.startsWith("page") })
    }

    @Test
    fun `nothing is asked with nobody signed in, nor known`() = test { channels ->
        who.value = null
        val shown = shown(channels)

        channels.rows(channel).first()
        assertEquals(listOf<Boolean?>(null), shown)
        assertEquals(listOf("page UCslow"), asked)

        who.value = "maya"
        assertEquals(listOf(null, false), shown)
    }

    @Test
    fun `a video of somebody else, or no answer, leaves it unknown`() = test { channels ->
        known = { metadata("UCother", subscribed = true) }
        val shown = shown(channels)
        channels.rows(channel).first()
        assertEquals(listOf<Boolean?>(null), shown)

        known = { null }
        assertNull(channels.subscribed(channel).first())
        known = { throw IllegalStateException("offline") }
        assertNull(channels.subscribed(channel).first())
    }

    @Test
    fun `following it shows at once and makes the lists old`() = test { channels ->
        val outdated = mutableListOf<Kind>()
        changed.onEach(outdated::add).launchIn(backgroundScope)
        val shown = shown(channels)
        channels.rows(channel).first()

        channels.setSubscribed(channel, true)
        channels.setSubscribed(channel, false)

        assertEquals(listOf(null, false, true, false), shown)
        assertEquals(listOf("subscribe UCslow", "unsubscribe UCslow"), asked.takeLast(2))
        assertEquals(listOf(Kind.Channel, Kind.Channel), outdated)
    }

    @Test
    fun `what the service does not take goes back`() = test { channels ->
        val shown = shown(channels)
        channels.rows(channel).first()
        refuses = true

        channels.setSubscribed(channel, true)

        assertEquals(listOf(null, false, true, false), shown)
    }

    @Test
    fun `it cannot be followed before it is known whether you do`() = test { channels ->
        channels.setSubscribed(channel, true)

        assertEquals(emptyList(), asked)
    }

    @Test
    fun `what is done in the player shows here`() = test { channels ->
        val shown = shown(channels)
        channels.rows(channel).first()

        EngineRequests(items, fake("getVideoId" to "a", "getChannelId" to "UCslow", "toString" to "a")).setSubscribed(true)
        EngineRequests(items, fake("getVideoId" to "z", "getChannelId" to "UCother", "toString" to "z")).setSubscribed(false)

        assertEquals(listOf(null, false, true), shown)
    }

    @Test
    fun `another account has its own answer`() = test { channels ->
        val shown = shown(channels)
        channels.rows(channel).first()
        known = { metadata("UCslow", subscribed = true) }

        who.value = "theo"

        assertEquals(listOf(null, false, null, true), shown)
    }
}
