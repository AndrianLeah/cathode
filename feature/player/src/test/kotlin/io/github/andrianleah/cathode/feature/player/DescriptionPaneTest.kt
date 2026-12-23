package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.Figure
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Drawing 20's description beside the video, where the drawing has it, in px. */
class DescriptionPaneTest : PlayerScreenTest() {
    private fun showDescription(state: PlayerState = PlayerSamples.video, how: About.() -> About = { this }) {
        player.state.value = state.run { copy(about = about?.how()) }
        show()
        open("description")
        if (player.state.value.about?.description?.isNotEmpty() == true) laidOut()
    }

    /** Waits for the text, which is laid out on a thread of its own. */
    private fun laidOut() = tv.compose.waitUntil(5_000) { tv.placed(hasTestTag("description text")).any { it.size.height > 0 } }

    private fun top() = tv.compose.onNodeWithTag("description text").fetchSemanticsNode().positionInRoot.y

    private fun textIs(text: String) = tv.compose.onNodeWithText(text).assertExists().let { }

    @Test
    fun `everything stands where the drawing has it, with the focus on the channel`() {
        showDescription()

        assertFocused("description's channel")
        assertEquals(208f, tv.bounds("figures").top)
        assertNear(Rect(1136f, 336f, 1492f, 448f), tv.bounds("description's channel"), px = 3f)
        assertEquals(480f, top())
        listOf("84K", "likes", "2.3M", "views", "21 Aug 2026", "published").forEach(::textIs)
        tv.savePicture("description")
    }

    @Test
    fun `OK on the channel opens its card, and Back comes back to it`() {
        showDescription()
        tv.press(Key.DirectionCenter)
        assertPane("channel pane")

        tv.back()

        assertPane("description pane")
        assertFocused("description's channel")
        assertCalls()
        tv.back()
        assertControls(focus = "description")
        assertCalls("reading false")
    }

    @Test
    fun `Down reads on by three lines, and Up comes back to the channel`() {
        showDescription()

        tv.press(Key.DirectionDown)
        assertFocused("description text's focus")
        assertEquals(360f, top(), 1f)
        tv.press(Key.DirectionDown)
        assertEquals(240f, top(), 1f)

        tv.press(Key.DirectionUp, times = 2)
        assertFocused("description text's focus")
        assertEquals(480f, top(), 1f)
        tv.press(Key.DirectionUp)
        assertFocused("description's channel")
        tv.press(Key.DirectionUp)
        assertFocused("description's channel")
        assertEquals(480f, top(), 1f)
    }

    @Test
    fun `further down it fades under the title, and stops where its last line is clear`() {
        showDescription()
        tv.press(Key.DirectionDown, times = 4)
        assertEquals(0f, top(), 1f)
        tv.savePicture("description-further-down")
        // Right under the title it is black, over what the text would have there.
        val under = tv.screen()
        assertTrue((1136 until 1856).all { x -> (208 until 212).all { y -> under[x, y].red < 0.1f } })

        tv.press(Key.DirectionDown, times = 20)

        val end = tv.compose.onNodeWithTag("description text").fetchSemanticsNode().run { positionInRoot.y + size.height }
        assertEquals(1080f - 48, end, 1f)
        assertFocused("description text's focus")
        // At the end nothing lies on the last line.
        assertTrue(tv.drawn(Rect(1136f, end - 40, 1856f, end)) { it.red > 0.85f }.width > 400)
    }

    @Test
    fun `a held key goes some ten steps a second`() {
        showDescription(PlayerSamples.video) { copy(description = "All night long. ".repeat(3_000)) }
        val from = top()
        tv.hold(Key.DirectionDown, ms = 2_000)
        later(1_000)

        val steps = (from - top()) / 120
        assertTrue(steps in 10f..20f, "$steps steps")
    }

    @Test
    fun `a text that fits does not take the focus`() {
        showDescription { copy(description = "Short.") }

        tv.press(Key.DirectionDown)

        assertFocused("description's channel")
        assertEquals(480f, top())
    }

    @Test
    fun `without a description there are the numbers and the channel`() {
        showDescription { copy(description = "") }

        assertGone("description text")
        tv.press(Key.DirectionDown)
        assertFocused("description's channel")
    }

    @Test
    fun `without a channel the text has the focus`() {
        showDescription { copy(channel = null) }

        assertGone("description's channel")
        assertFocused("description text's focus")
        tv.press(Key.DirectionDown)
        assertEquals(336f - 120, top(), 1f)
        tv.press(Key.DirectionUp, times = 3)
        assertFocused("description text's focus")
    }

    @Test
    fun `a live stream's numbers are of now`() {
        showDescription(PlayerSamples.live)

        listOf("2.1K", "likes", "1.1K", "watching", "12 Aug 2026", "started").forEach(::textIs)
    }

    @Test
    fun `what is not known is left out, and a sentence without its number stands whole`() {
        showDescription { copy(likes = null, views = Figure("Nobody has counted", null)) }

        assertEquals(0, tv.placed(hasText("likes")).size + tv.placed(hasText("views")).size)
        textIs("Nobody has counted")
        textIs("published")

        change { it.copy(about = it.about?.copy(views = null, published = null)) }
        assertGone("figures")
        assertEquals(208f, tv.bounds("description's channel").top)
    }

    @Test
    fun `numbers too wide for one line go on in the next`() {
        showDescription { copy(likes = "1,234,567,890", views = Figure("", "12,345,678,901"), published = Figure("", "21 September 2026")) }

        val figures = tv.bounds("figures")
        assertEquals(96f * 2 + 16, figures.height)
        assertTrue(figures.right <= 1856f)
    }

    @Test
    fun `read aloud, the text is one thing, and has the focus`() {
        showDescription()

        tv.compose.onNodeWithTag("description text's focus").assertContentDescriptionEquals(PlayerSamples.about.description)
        assertTrue(tv.placed(hasTestTag("description text")).none { SemanticsProperties.Text in it.config || SemanticsProperties.ContentDescription in it.config })
    }

    @Test
    fun `another language reads from its own side`() {
        showDescription { copy(description = "مرحبا بالعالم") }

        val drawn = tv.drawn(Rect(1136f, 480f, 1856f, 520f)) { it.red > 0.5f }
        assertTrue(drawn.right > 1840f && drawn.left > 1500f, "$drawn")
    }
}
