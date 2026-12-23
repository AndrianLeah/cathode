package io.github.andrianleah.cathode.core.engine

import com.google.android.exoplayer2.Player as Exo
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.ChatMessage
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Tracks
import io.github.andrianleah.cathode.core.model.YourSide
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@RunWith(RobolectricTestRunner::class)
class ShownTest {
    private class Fake : Playing {
        override var video: EngineVideo? = null
        override var playbackState = Exo.STATE_IDLE
        override var playWhenReady = true
    }

    private val player = Fake()
    private val suggestions = Suggestions(askMore = {})
    private val shown = Shown(player, suggestions)
    private val state get() = shown.state.value

    /** The engine goes to a video, as its screen hears of it. */
    private fun open(video: EngineVideo) {
        shown.onNewVideo()
        player.video = video
        shown.onVideo()
    }

    private fun begin() {
        shown.onOpen()
        player.playbackState = Exo.STATE_READY
        shown.onPlayer()
        shown.onPicture()
    }

    private fun suggest(id: Int, vararg videos: String) {
        suggestions.clear()
        suggestions.update(engineGroup(id, videos.map(::engineVideo)))
        shown.onSuggestions()
    }

    private fun about(description: String, comments: Pages<Comment>? = null, chat: Flow<ChatMessage>? = null) =
        About(null, null, null, null, description, comments, chat)

    private fun upNext() = state.upNext?.cards?.map { it.id }

    @Test
    fun `a new video starts with nothing of the one before but its speed`() {
        open(engineVideo("a"))
        begin()
        suggest(1, "a1")
        suggestions.update(engineGroup(2, listOf(engineChapter("One", 0), engineChapter("Two", 9_000))))
        shown.onSuggestions()
        shown.onTracks(Quality(1080), Tracks(), Tracks(listOf(Track("en", "English")), Track("en", "English")))
        shown.onSegments(listOf(Segment(SegmentKind.Intro, 0, 5_000)))
        shown.onProgress(9_000, 60_000, 20_000)
        shown.onAspect(0.5f)
        shown.onSpeed(1.5f)
        shown.onYours(YourSide(subscribed = true, Opinion.Liked))
        shown.onAbout("a", about("Nine nights"))
        shown.onCues(listOf("Over the lake"))
        assertEquals("Nine nights", state.about?.description)
        assertEquals(listOf("Over the lake", 2, 1, true), listOf(shown.caption.value, state.chapters.size, state.segments.size, state.hasPicture))
        assertEquals(YourSide(subscribed = true, Opinion.Liked), state.yours)

        open(engineVideo("b"))

        assertEquals("", shown.caption.value)
        assertEquals(Progress(), shown.progress.value)
        assertEquals("b", state.video?.id)
        assertEquals(1.5f, state.speed)
        assertEquals(PlayerState(video = state.video, speed = 1.5f), state)
    }

    @Test
    fun `what the service says is of the video that plays, never of the one before`() {
        open(engineVideo("a"))
        open(engineVideo("b"))

        shown.onAbout("a", about("The one before"))
        assertEquals(null, state.about)
        shown.onAbout("b", about("This one"))
        assertEquals("This one", state.about?.description)
        shown.onAbout(null, about("The service left the id out"))
        assertEquals("The service left the id out", state.about?.description)
    }

    @Test
    fun `when the service says it again, the comments and the chat that may be open stay`() {
        val comments = Pages { Page(emptyList<Comment>(), null) }
        val chat = flowOf<ChatMessage>()
        open(engineVideo("a"))
        shown.onAbout("a", about("One", comments, chat))

        shown.onAbout("a", about("Two", { Page(emptyList(), null) }, emptyFlow()))
        assertEquals("Two", state.about?.description)
        assertSame(comments, state.about?.comments)
        assertSame(chat, state.about?.chat)

        shown.onAbout("a", about("Turned off, and over"))
        assertEquals(about("Turned off, and over"), state.about)
    }

    @Test
    fun `until the new video's media opens, its player is still in the one before`() {
        open(engineVideo("a"))
        begin()
        shown.onProgress(9_000, 60_000, 20_000)

        open(engineVideo("b"))
        shown.onPlayer()
        shown.onProgress(9_500, 60_000, 20_000)
        shown.onPicture()
        assertEquals(listOf(Phase.Loading, Progress(), false), listOf(state.phase, shown.progress.value, state.hasPicture))

        shown.onOpen()
        player.playbackState = Exo.STATE_BUFFERING
        shown.onPlayer()
        assertEquals(Phase.Loading, state.phase)
        player.playWhenReady = false
        shown.onPlayer()
        assertEquals(Phase.Loading, state.phase) // Not paused: the engine asks it to play a moment later.
        player.playWhenReady = true
        player.playbackState = Exo.STATE_READY
        shown.onPlayer()
        shown.onProgress(200, 30_000, 5_000)
        shown.onPicture()
        assertEquals(listOf(Phase.Playing, Progress(200, 30_000, 5_000), true), listOf(state.phase, shown.progress.value, state.hasPicture))
    }

    @Test
    fun `the row changes with the video, unless Up next is open`() {
        open(engineVideo("a"))
        suggest(1, "a1", "a2")
        assertEquals(listOf("a1", "a2"), upNext())

        shown.browsing(true)
        open(engineVideo("b"))
        assertEquals(listOf("a1", "a2"), upNext())
        suggest(2, "b1")
        assertEquals(listOf("a1", "a2"), upNext())
        assertEquals("a2", suggestions.find("a2")?.videoId) // The engine's own, to open.

        shown.browsing(false)
        assertEquals(listOf("b1"), upNext())
        open(engineVideo("c"))
        assertEquals(null, upNext())
    }

    @Test
    fun `Up next closed before the new video's rows came shows none of the old ones`() {
        open(engineVideo("a"))
        suggest(1, "a1")
        shown.browsing(true)
        open(engineVideo("b"))

        shown.browsing(false)

        assertEquals(null, upNext())
    }

    @Test
    fun `why there is nothing to play stays until media opens`() {
        open(engineVideo("a", title = "Live in 2 hours") { isUpcoming = true })
        shown.onTitle(player.video?.titleFull)
        assertEquals(Phase.Upcoming("Live in 2 hours"), state.phase)

        begin()
        assertEquals(Phase.Playing, state.phase)
    }
}
