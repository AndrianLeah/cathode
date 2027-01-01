package io.github.andrianleah.cathode.core.feed

import androidx.compose.foundation.focusGroup
import androidx.activity.FullyDrawnReporter
import androidx.activity.FullyDrawnReporterOwner
import androidx.activity.compose.LocalFullyDrawnReporterOwner
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.andrianleah.cathode.core.designsystem.component.RowPicture
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import io.github.andrianleah.cathode.core.designsystem.R as Icons

/** The places are those of drawings 9, 10 and 24, in their px. While something loads it turns for ever: the clock moves by hand. */
@RunWith(RobolectricTestRunner::class)
class ListsPageTest {
    @get:Rule val tv = TvRule()

    private var lists = playlists(3)
    private var listsAsked = 0
    private var readLists: suspend () -> List<VideoList> = { lists }

    /** What the service answers for the list with that id, where that is not nine videos at once. */
    private val answers = mutableMapOf<String, Flow<List<VideoRow>>>()
    private val asked = mutableListOf<String>()
    private val outdated = MutableSharedFlow<Kind>(extraBufferCapacity = 1)
    private val connection = FakeConnection()
    private val opened = mutableListOf<String>()

    /** What hears that the page shows, as the app's screen does. */
    private val drawn = object : FullyDrawnReporterOwner {
        override val fullyDrawnReporter = FullyDrawnReporter({ it.run() }) {}
    }
    private val passed = mutableListOf<Key>()
    private val aside = FocusRequester()
    private val page = FocusRequester()

    private val screen = FakeScreen()

    private fun playlists(count: Int) = List(count) { VideoList("$it", Kind.Playlist, "List $it") }
    private fun row(list: String, count: Int = 9) =
        VideoRow("", List(count) { Video("$list-$it", "Video $it", "", "", null, null, null) })

    private fun show(settles: Boolean = true, sections: (VideoList, VideoRow) -> List<VideoRow> = { _, row -> listOf(row) }) {
        tv.compose.mainClock.autoAdvance = false
        val loader = ListsLoader(
            source = { listsAsked++; readLists() },
            videos = { asked += it.id; answers[it.id] ?: flowOf(listOf(row(it.id))) },
            outdated = outdated,
            connection = connection,
            scope = CoroutineScope(Dispatchers.Main.immediate),
            now = { 0 },
        )
        tv.show {
            CompositionLocalProvider(LocalLifecycleOwner provides screen, LocalFullyDrawnReporterOwner provides drawn) {
                CathodeTheme {
                    Box(
                        Modifier
                            .onKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown) passed += event.key
                                event.key == Key.DirectionLeft // As the shell does: it is for the rail.
                            }
                            .focusRequester(page)
                            .focusGroup(),
                    ) {
                        ListsPage(
                            loader,
                            look = {
                                val icon = RowPicture.Symbol(Icons.drawable.symbol_history, Icons.drawable.symbol_history)
                                ListLook(it.title, icon, EmptyText("Nothing in ${it.title}", "Yet.", Icons.drawable.symbol_schedule))
                            },
                            onOpen = { opened += it.id },
                            sections = sections,
                        )
                    }
                    // Far from the column: what Android finds by itself, once what had the focus has gone, is what is nearest the top.
                    Box(Modifier.fillMaxSize().wrapContentSize(Alignment.BottomEnd).size(1.dp).focusRequester(aside).focusable().testTag("aside"))
                }
            }
        }
        if (settles) settle()
    }

    private fun settle(ms: Long = 1_000) {
        tv.compose.waitForIdle() // With the clock moved by hand, what a key changed is only heard of so.
        tv.compose.mainClock.advanceTimeBy(ms)
    }

    private fun press(vararg names: String) = names.forEach { name ->
        val key = when (name) {
            "left" -> Key.DirectionLeft
            "right" -> Key.DirectionRight
            "up" -> Key.DirectionUp
            "down" -> Key.DirectionDown
            else -> Key.DirectionCenter
        }
        tv.press(key)
        settle()
    }

    private fun back() {
        tv.back()
        settle()
    }

    private fun assertFocused(tag: String) {
        tv.compose.onNodeWithTag(tag).assertIsFocused()
    }

    private fun assertFirstVideo(of: String) {
        press("ok")
        assertEquals("$of-0", opened.last())
    }

    @Test
    fun `as the page opens the names in the column come a few with each frame`() {
        fun there() = (0..19).count { tv.placed(hasTestTag("list $it")).isNotEmpty() }
        lists = playlists(20)
        show(settles = false)
        val coming = listOf(0, there()) + List(9) { tv.compose.mainClock.advanceTimeByFrame().run { there() } }
        assertTrue(coming.zipWithNext().all { (before, after) -> after - before in 0..4 }, "$coming")
        assertEquals(11, coming.last())
    }

    @Test
    fun `it opens on the first list, with the focus on its first video`() {
        show()

        assertFocused("card 0 0")
        tv.compose.onNodeWithTag("list 0").assertIsSelected()
        assertEquals(listOf(48f, 144f, 240f), (0..2).map { tv.bounds("list $it").top })
        assertEquals(176f, tv.bounds("list 0").left)
        assertEquals(600f, tv.bounds("picture", inside = "card 0 0").left, 1f)
        assertEquals(1060f, tv.bounds("picture", inside = "card 0 0").right, 1f)
        assertFirstVideo(of = "0")
        assertEquals(listOf("0"), asked)
    }

    @Test
    fun `Left on the first video goes to its list, and the videos rest`() {
        show()
        press("right", "left", "left")

        assertFocused("list 0")
        tv.compose.onNodeWithTag("list 0").assertIsNotSelected()
        assertEquals(980f, tv.bounds("picture", inside = "card 0 0").right, 1f)
        assertEquals(emptyList(), passed)

        press("left")
        assertEquals(listOf(Key.DirectionLeft), passed)
    }

    @Test
    fun `a held Left stops at the first video`() {
        show()
        press("right", "right")
        tv.hold(Key.DirectionLeft, 1_500)
        settle()

        assertFocused("card 0 0")
    }

    @Test
    fun `Back goes from the videos to their list, and from there it is the page's`() {
        show()
        press("down", "right")
        back()
        assertFocused("list 0")
        assertEquals(false, tv.left)

        back()
        assertTrue(tv.left)
    }

    @Test
    fun `OK and Right go from a list to its videos`() = listOf("ok", "right").forEachIndexed { time, key ->
        if (time == 0) show()
        press("left", "down", key)

        assertFocused("card 0 0")
        tv.compose.onNodeWithTag("list ${time + 1}").assertIsSelected()
        assertFirstVideo(of = "${time + 1}")
    }

    @Test
    fun `Up on the first list and Down on the last stay there`() {
        show()
        press("left", "up")
        assertFocused("list 0")

        press("down", "down", "down")
        assertFocused("list 2")
    }

    @Test
    fun `the next list's videos show once the focus has rested on it, and until then those before stay`() {
        show()
        press("left")
        tv.press(Key.DirectionDown)
        settle(250)
        assertFocused("list 1")
        assertEquals(listOf("0"), asked)
        assertEquals(1, tv.placed(hasTestTag("card 0 0")).size)

        settle(100)
        assertEquals(listOf("0", "1"), asked)
        assertFocused("list 1")
    }

    @Test
    fun `lists passed with Down held are not asked for`() {
        lists = playlists(10)
        show()
        press("left")
        tv.hold(Key.DirectionDown, 2_000)
        settle()

        assertFocused("list 9")
        assertEquals(listOf("0", "9"), asked)
    }

    @Test
    fun `OK on a list before its videos have come waits for them, and Left goes back`() {
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        answers["1"] = rows
        show()
        press("left", "down", "right")
        assertFocused("feed")
        tv.compose.onNodeWithTag("list 1").assertIsSelected()
        press("up", "down")
        assertFocused("feed")

        press("left")
        assertFocused("list 1")

        press("right")
        rows.tryEmit(listOf(row("1")))
        settle()
        assertFocused("card 0 0")
    }

    @Test
    fun `videos that come after the lists take the focus, and it shows on them`() {
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        answers["0"] = rows
        show()
        assertFocused("feed")

        rows.tryEmit(listOf(row("0")))
        settle()

        assertFocused("card 0 0")
        tv.compose.onNodeWithTag("list 0").assertIsSelected()
        assertEquals(1060f, tv.bounds("picture", inside = "card 0 0").right, 1f)
        press("left")
        assertFocused("list 0")
    }

    @Test
    fun `an empty list says so in its own words, and the focus is on the list`() {
        answers["0"] = flowOf(emptyList())
        show()
        assertFocused("list 0")
        tv.compose.onNodeWithTag("list 0").assertIsNotSelected()
        tv.compose.onNodeWithText("Nothing in List 0").assertExists()

        press("ok", "right")
        assertFocused("list 0")
        press("down", "right")
        assertFocused("card 0 0")
    }

    @Test
    fun `a list that could not be read says so beside the column, and is asked for again by itself`() {
        answers["1"] = flow { throw IOException("500") }
        show()
        press("left", "down")
        assertFocused("list 1")
        tv.compose.onNodeWithText("Something went wrong").assertExists()

        press("right", "up", "down", "right")
        assertFocused("action")
        press("left", "right")
        answers["1"] = flowOf(listOf(row("1")))
        press("ok")

        assertFocused("card 0 0")
        assertEquals(listOf("0", "1", "1"), asked)
        assertEquals(1, listsAsked)
    }

    @Test
    fun `offline is said of the list you are on, and the others keep what they have`() {
        answers["1"] = flow { throw IOException("no network") }
        show()
        connection.online.value = false
        press("left", "down")
        tv.compose.onNodeWithText("You're offline").assertExists()

        press("up", "right")
        assertFocused("card 0 0")
    }

    @Test
    fun `each list keeps its place, and is not asked for twice`() {
        show()
        press("down", "right", "right")
        assertFocused("card 1 2")
        back()
        press("down", "right")
        assertFocused("card 0 0")
        back()
        press("up", "right")

        assertFocused("card 1 2")
        assertEquals(listOf("0", "1"), asked)
    }

    @Test
    fun `what the player has changed loads again as you come back, from its first video`() {
        lists = listOf(VideoList("history", Kind.History, "History"), VideoList("liked", Kind.Liked, "Liked"))
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        answers["history"] = rows
        show()
        rows.tryEmit(listOf(row("history")))
        settle()
        press("down")
        assertFocused("card 1 0")
        screen.leave()
        outdated.tryEmit(Kind.History)
        settle()
        assertEquals(listOf("history"), asked)

        screen.comeBack()
        settle()
        assertFocused("feed")
        rows.tryEmit(listOf(row("history")))
        settle()

        assertEquals(listOf("history", "history"), asked)
        assertFocused("card 0 0")
    }

    @Test
    fun `the dot goes once the videos of that list have shown`() {
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        answers["1"] = rows
        lists = playlists(3).map { it.copy(hasNew = it.id != "0") }
        show()
        press("left", "down")
        tv.compose.onNodeWithContentDescription("List 1, new videos").assertExists()

        rows.tryEmit(listOf(row("1")))
        settle()

        tv.compose.onNodeWithContentDescription("List 1").assertExists()
        tv.compose.onNodeWithContentDescription("List 2, new videos").assertExists()
        assertFocused("list 1")
    }

    @Test
    fun `however many lists there are, one more shows past the one you are on`() {
        lists = playlists(400)
        show()
        press("left")
        repeat(30) { tv.press(Key.DirectionDown) }
        settle()
        assertFocused("list 30")
        assertEquals(816f, tv.bounds("list 30").top, 1f)

        repeat(20) { tv.press(Key.DirectionUp) }
        settle()
        assertFocused("list 10")
        assertEquals(144f, tv.bounds("list 10").top, 1f)

        tv.hold(Key.DirectionUp, 2_000)
        settle()
        assertEquals(48f, tv.bounds("list 0").top, 1f)
    }

    @Test
    fun `while the lists are on their way the focus waits, and it takes what comes`() {
        val answer = CompletableDeferred<List<VideoList>>()
        readLists = { answer.await() }
        show()
        assertFocused("feed")
        press("ok", "left")
        assertEquals(listOf(Key.DirectionCenter, Key.DirectionLeft), passed)

        answer.complete(lists)
        settle()
        assertFocused("card 0 0")
    }

    /** Android waits for this to know that Cathode has started, and so does the opening over the first page. */
    @Test
    fun `it says that it shows once the lists are there, not while they are on their way`() {
        val answer = CompletableDeferred<List<VideoList>>()
        readLists = { answer.await() }
        show()
        assertEquals(false, drawn.fullyDrawnReporter.isFullyDrawnReported)

        answer.complete(lists)
        settle()
        assertEquals(true, drawn.fullyDrawnReporter.isFullyDrawnReported)
    }

    @Test
    fun `lists that could not be read say so, and Try again asks for them`() {
        readLists = { throw IOException("500") }
        show()
        assertFocused("action")

        readLists = { lists }
        press("ok")

        assertFocused("card 0 0")
        assertEquals(2, listsAsked)
    }

    @Test
    fun `what comes while the focus is elsewhere leaves it there, and coming back finds it`() {
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        answers["0"] = rows
        show()
        tv.compose.runOnUiThread { aside.requestFocus() }
        rows.tryEmit(listOf(row("0")))
        settle()
        assertFocused("aside")

        tv.compose.runOnUiThread { page.requestFocus() }
        settle()
        assertFocused("card 0 0")

        press("left", "down")
        tv.compose.runOnUiThread { aside.requestFocus() }
        settle()
        tv.compose.runOnUiThread { page.requestFocus() }
        settle()
        assertFocused("list 1")
    }

    @Test
    fun `OK or Right on an empty list asks for its videos again, and goes to them if there are any now`() {
        val answer = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        fun answer(rows: List<VideoRow>) {
            answer.tryEmit(rows)
            settle()
        }
        answers["1"] = answer.take(1)
        show()
        press("left", "down")
        answer(emptyList())
        tv.compose.onNodeWithText("Nothing in List 1").assertExists()

        press("ok")
        tv.compose.onNodeWithText("Nothing in List 1").assertDoesNotExist()
        answer(emptyList())
        tv.compose.onNodeWithText("Nothing in List 1").assertExists()
        assertFocused("list 1")

        press("right")
        answer(listOf(row("1")))
        assertFocused("card 0 0")
        assertFirstVideo(of = "1")
    }

    @Test
    fun `an empty list that comes while the focus is elsewhere leaves it there too`() {
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        answers["0"] = rows.take(1)
        show()
        tv.compose.runOnUiThread { aside.requestFocus() }
        rows.tryEmit(emptyList())
        settle()
        assertFocused("aside")

        tv.compose.runOnUiThread { page.requestFocus() }
        settle()
        assertFocused("list 0")
    }

    @Test
    fun `an app that had to stop comes back to the list and the video`() {
        show()
        press("left", "down", "right", "down", "right")
        assertFocused("card 1 1")

        tv.restore()
        settle()

        assertFocused("card 1 1")
        press("ok")
        assertEquals("1-4", opened.last())
        back()
        assertFocused("list 1")
    }

    @Test
    fun `a page may divide a list's videos in sections`() {
        show(sections = { _, row -> listOf(VideoRow("New", row.cards.take(1)), VideoRow("Before", row.cards.drop(1), row.next)) })

        tv.compose.onNodeWithText("Before").assertExists()
        press("down", "ok")
        assertEquals("0-1", opened.last())
    }
}
