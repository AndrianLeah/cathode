package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.model.NextPage
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoPage
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.awaitCancellation
import org.junit.Test

class UpNextTest : PlayerScreenTest() {
    private val upNext = PlayerSamples.upNext

    private fun picture(card: Int) = tv.bounds("picture", inside = "card 0 $card")

    private fun open() {
        pressOk()
        tv.press(Key.DirectionDown)
    }

    private fun more(name: String, count: Int): List<Video> = List(count) { upNext.cards[0].copy(id = "$name $it") }

    private fun follow(row: VideoRow?): (PlayerState) -> PlayerState = { it.copy(upNext = row) }

    @Test
    fun `under the controls the cards show their tops, all alike`() {
        show()
        assertGone("card 0 0")
        pressOk()

        assertControls()
        listOf(96f, 632f, 1168f, 1704f).forEachIndexed { card, x ->
            assertEquals(1032f, picture(card).top, 1f)
            assertEquals(x, picture(card).left, 1f)
            assertEquals(496f, picture(card).width, 1f)
        }
        tv.press(Key.DirectionUp)
        assertSeeking()
        assertGone("card 0 0")
    }

    @Test
    fun `Down brings them up, in the controls' place`() {
        show()
        open()

        assertUpNext()
        assertFocused("card 0 0")
        assertNear(Rect(96f, 507f, 680f, 836f), picture(0))
        assertNear(Rect(720f, 507f, 1216f, 786f), picture(1))
        val title = tv.compose.onNodeWithText("Up next").fetchSemanticsNode().boundsInRoot
        assertEquals(listOf(96f, 403f, 483f), listOf(title.left, title.top, title.bottom))
        assertCalls("browsing true")
        later(10_000)
        assertUpNext()
    }

    @Test
    fun `Compact cards show their tops as far, and stand lower once open`() {
        cards = CardSize.Compact
        show()
        pressOk()
        listOf(96f, 516f, 936f, 1356f).forEachIndexed { card, x ->
            assertEquals(1032f, picture(card).top, 1f)
            assertEquals(x, picture(card).left, 1f)
        }
        tv.press(Key.DirectionDown)

        assertUpNext()
        assertFocused("card 0 0")
        assertNear(Rect(96f, 601f, 556f, 860f), picture(0))
        assertEquals(497f, tv.compose.onNodeWithText("Up next").fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun `the black behind them reaches as high as their heading asks`() {
        fun assertReaches(height: Float) = assertEquals(height, tv.bounds("up next scrim").height, 1f)
        val watched = upNext.copy(cards = upNext.cards.map { it.copy(id = "watched ${it.id}", watched = 0.3f) })
        show()
        open()
        assertReaches(930f)
        change(follow(watched))
        assertReaches(958f) // The room for a wave.

        cards = CardSize.Compact
        assertReaches(828f)
        change(follow(upNext))
        assertReaches(800f)
    }

    @Test
    fun `cards with a wave of what was watched end where the others do`() {
        show()
        open()
        val bottom = tv.bounds("card 0 0").bottom

        change(follow(upNext.copy(cards = upNext.cards.map { it.copy(id = "watched ${it.id}", watched = 0.3f) })))

        assertEquals(bottom, tv.bounds("card 0 0").bottom, 1f)
    }

    @Test
    fun `Up and Back send them back, with the focus on play`() {
        show()
        open()
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("card 0 2")
        tv.press(Key.DirectionUp)
        assertControls()
        assertEquals(1032f, picture(0).top, 1f)
        assertCalls("browsing true", "browsing false")

        tv.press(Key.DirectionDown)
        tv.back()
        assertControls()
        assertCalls("browsing true", "browsing false")
        assertEquals(0, leaves)
    }

    @Test
    fun `they come and go on a spring`() {
        show()
        pressOk()
        tv.compose.mainClock.autoAdvance = false
        tv.press(Key.DirectionDown)
        val tops = List(30) {
            tv.compose.mainClock.advanceTimeByFrame()
            picture(0).top
        }
        assertTrue(tops.count { it > 520f && it < 1_020f } > 5, "$tops")
        assertTrue(tops.zipWithNext().all { (before, after) -> before - after < 150f }, "$tops")
    }

    @Test
    fun `OK plays the card, and only the video shows`() {
        show()
        open()
        tv.press(Key.DirectionRight)
        pressOk()

        assertVideo()
        assertGone("card 0 0")
        assertHasFocus()
        assertCalls("browsing true", "open ${upNext.cards[1].id}", "browsing false")
    }

    @Test
    fun `Left on the first card and Down stay there`() {
        show()
        open()
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionDown)

        assertFocused("card 0 0")
        assertUpNext()
    }

    @Test
    fun `near its end the row asks for more, once at a time`() {
        var asked = 0
        val never = NextPage<Video> { asked++; awaitCancellation() }
        val page = NextPage { asked++; VideoPage(more("b", 6), never) }
        player.state.value = player.state.value.copy(upNext = VideoRow("", more("a", 10), page))
        show()
        pressOk()
        assertEquals(0, asked)
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionRight, times = 4)
        assertEquals(0, asked)

        tv.press(Key.DirectionRight)
        assertEquals(1, asked)
        tv.press(Key.DirectionRight, times = 7)
        assertFocused("card 0 12")
        assertEquals(2, asked)

        tv.press(Key.DirectionRight, times = 5)
        assertFocused("card 0 15")
        assertEquals(2, asked)
    }

    @Test
    fun `more that cannot be read leaves the row, and is asked for again`() {
        var asked = 0
        val page = NextPage { if (asked++ == 0) throw IOException("no") else VideoPage(more("b", 2), null) }
        player.state.value = player.state.value.copy(upNext = VideoRow("", more("a", 1), page))
        show()
        open()
        assertEquals(1, asked)
        assertGone("card 0 1")

        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionRight)

        assertFocused("card 0 1")
    }

    @Test
    fun `with nothing to come nothing shows under the controls`() {
        player.state.value = player.state.value.copy(upNext = VideoRow("", emptyList()))
        show()
        pressOk()

        assertGone("card 0 0")
        tv.press(Key.DirectionDown)
        assertControls()
        assertCalls()
    }

    @Test
    fun `the video changes while they are open, and they stay as they are`() {
        show()
        open()
        tv.press(Key.DirectionRight, times = 2)

        change { PlayerState(video = upNext.cards[0], upNext = upNext) }

        assertFocused("card 0 2")
        assertUpNext()
    }

    @Test
    fun `another video's row starts from its first card`() {
        show()
        open()
        tv.press(Key.DirectionRight, times = 2)
        tv.press(Key.DirectionUp)

        change(follow(VideoRow("", more("c", 5))))
        tv.press(Key.DirectionDown)

        assertFocused("card 0 0")
    }

    @Test
    fun `the row that got longer stays on its card`() {
        show()
        open()
        tv.press(Key.DirectionRight, times = 2)
        tv.press(Key.DirectionUp)

        change(follow(upNext.copy(cards = upNext.cards + more("d", 5))))
        tv.press(Key.DirectionDown)

        assertFocused("card 0 2")
    }

    @Test
    fun `Up next is drawing 13`() {
        showPicture("aurora-lake")
        open()
        tv.savePicture("up-next")
    }

    @Test
    fun `with Compact cards it is its drawing too`() {
        cards = CardSize.Compact
        showPicture("aurora-lake")
        open()
        tv.savePicture("up-next-compact")
    }
}
