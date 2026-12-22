package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Chapter
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import com.google.android.exoplayer2.Player as Exo

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlayerMappingTest {
    private fun phase(
        unplayable: Boolean = false,
        excuse: String? = null,
        opened: Boolean = true,
        begun: Boolean = true,
        engine: Int = Exo.STATE_READY,
        wanted: Boolean = true,
    ) = playerPhase(unplayable, excuse, opened, begun, engine, wanted)

    @Test
    fun `a video the engine marks unplayable has failed, with the reason the engine gives`() {
        assertEquals(Phase.Failed("Private video"), phase(unplayable = true, excuse = "Private video", opened = false))
        assertEquals(Phase.Failed("Removed"), phase(unplayable = true, excuse = "Removed", opened = true, engine = Exo.STATE_READY))
    }

    @Test
    fun `an error the engine is still mending is a wait, not a failure`() {
        // The engine's player stops at an error, and its fixer opens the video again.
        assertEquals(Phase.Loading, phase(engine = Exo.STATE_IDLE))
    }

    @Test
    fun `a video with media plays, waits or is paused as its player says`() {
        assertEquals(Phase.Playing, phase(engine = Exo.STATE_READY))
        assertEquals(Phase.Loading, phase(engine = Exo.STATE_BUFFERING))
        assertEquals(Phase.Paused, phase(engine = Exo.STATE_READY, wanted = false))
        assertEquals(Phase.Paused, phase(engine = Exo.STATE_BUFFERING, wanted = false))
        assertEquals(Phase.Paused, phase(engine = Exo.STATE_ENDED))
    }

    @Test
    fun `before its media opens a video is loading, never paused`() {
        assertEquals(Phase.Loading, phase(opened = false, engine = Exo.STATE_IDLE))
        assertEquals(Phase.Loading, phase(opened = false, engine = Exo.STATE_READY, wanted = false))
    }

    @Test
    fun `a video that has not begun is loading, though the engine starts it a moment after it opens`() {
        assertEquals(Phase.Loading, phase(begun = false, engine = Exo.STATE_BUFFERING, wanted = false))
        assertEquals(Phase.Loading, phase(begun = false, engine = Exo.STATE_BUFFERING))
    }

    @Test
    fun `a video the engine finished loading with nothing to play is upcoming`() {
        // A premiere or a live stream before it starts: the engine's loader opens no media and says when in the title.
        assertEquals(Phase.Upcoming("Premieres in 3 hours"), phase(excuse = "Premieres in 3 hours", opened = false, engine = Exo.STATE_IDLE))
        assertEquals(Phase.Upcoming(""), phase(excuse = "", opened = false))
    }

    @Test
    fun `a title says why there is nothing to play only when it is the service's own reason`() {
        val video = engineVideo("a", title = "The moon tonight")

        // The service gave no reason: the engine sets no title at all.
        assertEquals("", video.excuseIn(null))
        assertEquals("Premieres in 3 hours", video.excuseIn("Premieres in 3 hours", reason = "Premieres in 3 hours"))
        // The text of an error it goes on to mend.
        assertNull(video.excuseIn("loadFormatInfo error: SocketTimeoutException", reason = null))
    }

    private fun EngineVideo.excuseIn(title: String?, reason: String?): String? {
        // As the engine does before it sets the title: what a video says in place of its title is the service's reason.
        sync(fake<com.liskovsoft.mediaserviceinterfaces.data.MediaItemFormatInfo>(
            "getPlayabilityReason" to reason, "isLive" to false, "getDescription" to null, "getVolumeLevel" to 1f, "isUnplayable" to false,
        ))
        return excuseIn(title)
    }

    @Test
    fun `the video that plays keeps its title when the engine puts a reason there`() {
        val video = engineVideo("a", title = "The moon tonight", second = "Long Exposure • 3 watching")
        video.excuseIn("Private video", reason = "Private video")

        val shown = video.playing()

        assertEquals("The moon tonight", shown.title)
        assertEquals("Long Exposure" to "3 watching", shown.channel to shown.details)
    }

    @Test
    fun `a video opened from a row is known at once`() {
        val chosen = Video("a", "The moon tonight", "Long Exposure", "540K views · 1 year ago", Badge.Text("21:37"), 0.35f, "moon.jpg")
        assertEquals(chosen, chosen.toEngine().playing())
        assertEquals(chosen, chosen.toEngine().toVideo())

        val live = Video("b", "The bay", "", "2.2K watching", Badge.Live, null, null)
        assertEquals(live.copy(channel = "2.2K watching", details = ""), live.toEngine().playing())
    }

    // Up next and the chapters

    private val asked = mutableListOf<EngineVideo>()
    private val suggestions = Suggestions(asked::add)

    @Test
    fun `up next is the first row that holds no chapters, without Shorts`() {
        suggestions.update(engineGroup(1, listOf(engineChapter("Start", 0), engineChapter("End", 60_000)), "Chapters"))
        suggestions.update(engineGroup(2, listOf(engineVideo("s") { isShorts = true }), "Shorts"))
        suggestions.update(engineGroup(3, listOf(engineVideo("a"), engineVideo("s") { isShorts = true }, engineVideo("b"))))
        suggestions.update(engineGroup(4, listOf(engineVideo("c")), "More"))

        val row = assertNotNull(suggestions.upNext(playing = "x"))

        assertEquals(listOf("a", "b"), row.videos.map { it.id })
        assertNull(row.next)
    }

    @Test
    fun `in a playlist, up next is what comes after the video that plays`() {
        suggestions.update(engineGroup(1, listOf(engineVideo("a"), engineVideo("b"), engineVideo("c")), "Playlist"))
        suggestions.update(engineGroup(2, listOf(engineVideo("d"))))

        assertEquals(listOf("c"), suggestions.upNext(playing = "b")?.videos?.map { it.id })
        assertEquals(listOf("d"), suggestions.upNext(playing = "c")?.videos?.map { it.id })
    }

    @Test
    fun `nothing suggested is no row`() {
        assertNull(suggestions.upNext(playing = "x"))
        suggestions.update(null)
        suggestions.update(engineGroup(1, emptyList()))
        assertNull(suggestions.upNext(playing = "x"))
        assertTrue(suggestions.isEmpty)
    }

    @Test
    fun `the end of the row asks the engine for more, and is done when the row has grown`() = runTest {
        val videos = mutableListOf(engineVideo("a"), engineVideo("b"))
        val group = engineGroup(1, videos, nextPage = "more")
        suggestions.update(group)
        val next = assertNotNull(suggestions.upNext(playing = "x")?.next)

        val page = async { next.load() }
        runCurrent()
        assertEquals(listOf("b"), asked.map { it.videoId })
        assertTrue(page.isActive)

        videos += engineVideo("c")
        suggestions.update(group)
        assertEquals(listOf("c"), page.await().videos.map { it.id })
        assertNotNull(page.await().next)
    }

    @Test
    fun `an engine that never answers ends the wait with an empty page`() = runTest {
        suggestions.update(engineGroup(1, listOf(engineVideo("a")), nextPage = "more"))

        val page: VideoPage = assertNotNull(suggestions.upNext(playing = "x")?.next).load()

        assertEquals(10_000, currentTime)
        assertEquals(emptyList(), page.videos)
        assertNotNull(page.next)
    }

    @Test
    fun `a row the engine has put aside has no more of it`() = runTest {
        suggestions.update(engineGroup(1, listOf(engineVideo("a")), nextPage = "more"))
        val next = assertNotNull(suggestions.upNext(playing = "x")?.next)
        val page = async { next.load() }
        runCurrent()

        suggestions.clear()
        suggestions.update(engineGroup(2, listOf(engineVideo("z"))))

        assertEquals(VideoPage(emptyList(), null), page.await())
    }

    @Test
    fun `a video of the row is given back as the engine's own, even after the row has changed`() {
        val chosen = engineVideo("b")
        suggestions.update(engineGroup(1, listOf(engineVideo("a"), chosen)))
        suggestions.upNext(playing = "x")
        suggestions.clear()

        assertSame(chosen, suggestions.find("b"))
        assertNull(suggestions.find("z"))
    }

    @Test
    fun `the engine can replace a row, add to it and take videos away`() {
        val group = engineGroup(1, mutableListOf(engineVideo("a"), engineVideo("b")))
        suggestions.update(group)
        suggestions.update(engineGroup(2, listOf(engineVideo("c"))))
        assertEquals(1, suggestions.indexOf(engineGroup(2, emptyList())))
        assertEquals(-1, suggestions.indexOf(engineGroup(3, emptyList())))

        suggestions.update(engineGroup(1, listOf(engineVideo("d"))).apply { action = VideoGroup.ACTION_REPLACE })
        assertEquals(listOf("d"), suggestions.upNext(playing = "x")?.videos?.map { it.id })
        assertEquals(0, suggestions.indexOf(group))

        suggestions.remove(engineGroup(1, listOf(engineVideo("d"))))
        assertEquals(listOf("c"), suggestions.upNext(playing = "x")?.videos?.map { it.id })
    }

    @Test
    fun `chapters are in order, and there are none when there is only one`() {
        suggestions.update(engineGroup(1, listOf(engineChapter("Late", 60_000, "late.jpg"), engineChapter("Early", 0))))
        assertEquals(listOf(Chapter("Early", 0, null), Chapter("Late", 60_000, "late.jpg")), suggestions.chapters)

        suggestions.clear()
        suggestions.update(engineGroup(1, listOf(engineChapter("Everything", 0))))
        assertEquals(emptyList(), suggestions.chapters)
    }
}
