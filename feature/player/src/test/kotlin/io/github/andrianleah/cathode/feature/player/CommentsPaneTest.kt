package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import io.github.andrianleah.cathode.core.model.Replies
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test
import java.io.IOException
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Drawing 19's comments beside the video, where the drawing has them, in px. */
class CommentsPaneTest : PlayerScreenTest() {
    private val pane = Rect(1136f, 208f, 1856f, 1080f)
    /** Beside the video all comes in through a layer, which may take a shade off. */
    private val white = { colour: Color -> colour.red > 0.93f }

    private fun showComments(comments: Pages<Comment> = Pages { Page(PlayerSamples.comments, null) }) {
        player.state.value = PlayerSamples.video.run { copy(about = about?.copy(comments = comments)) }
        show()
        open("comments")
    }

    /** Waits for the comments, which are laid out on a thread of their own. */
    private fun areThere(least: Int = 1) = tv.compose.waitUntil(5_000) { cards().size >= least }.also { later(1_000) }

    private fun cards() = tv.placed(hasTestTag("comment"))

    /** Where the drawing has them, to a pixel: Android gives the larger text one more than its lines have. */
    private fun assertStand(vararg tops: Float) {
        val at = cards().map { it.positionInRoot.y }
        assertTrue(at.size >= tops.size && tops.indices.all { abs(tops[it] - at[it]) <= 1f }, "$at")
    }

    private fun said(words: String) = tv.compose.onNodeWithTag("comment list").assertContentDescriptionEquals(words).let { }

    private fun words(comment: Comment) = tv.compose.onNodeWithTag("comment list").fetchSemanticsNode()
        .config[SemanticsProperties.ContentDescription].single().startsWith("${comment.author}, ${comment.age}, ${comment.text}")

    private fun one(text: String, author: String = "Somebody", likes: String = "") = Comment("one", author, null, "a day ago", text, likes, null)

    @Test
    fun `everything stands where the drawing has it`() {
        showComments()
        areThere(least = 4)

        assertStand(208f, 512f, 740f, 888f)
        assertNear(Rect(1136f, 208f, 1455f, 288f), tv.drawn(Rect(1100f, 200f, 1900f, 300f), white), px = 3f)
        assertFocused("comment list")
        tv.savePicture("comments")
    }

    @Test
    fun `a step brings the next to the top, and the one before is out of sight`() {
        showComments()
        areThere(least = 4)

        tv.press(Key.DirectionDown)
        later(1_000)

        assertTrue(words(PlayerSamples.comments[1]))
        assertEquals(208f, tv.drawn(Rect(1100f, 190f, 1900f, 1000f), white).top, 1f)
        assertEquals(SysColor.surface, tv.colorAt(Offset(1176f, 190f)))
        tv.press(Key.DirectionDown, times = 5)
        later(1_000)
        assertTrue(words(PlayerSamples.comments[3]))
        assertEquals(208f, tv.drawn(Rect(1100f, 190f, 1900f, 1000f), white).top, 1f)
        tv.press(Key.DirectionUp, times = 5)
        later(1_000)
        assertTrue(words(PlayerSamples.comments[0]))
    }

    @Test
    fun `OK opens the replies, as in draft 01, and Back returns to the comment`() {
        showComments()
        areThere(least = 4)
        tv.press(Key.DirectionCenter)
        tv.compose.onNodeWithText("24 replies").assertExists()
        areThere(least = 4)

        assertStand(208f, 436f, 696f, 844f)
        assertTrue(words(PlayerSamples.replies[0]))
        tv.savePicture("replies")
        tv.press(Key.DirectionUp)
        assertTrue(words(PlayerSamples.replies[0]))
        tv.press(Key.DirectionCenter)

        tv.back()
        tv.compose.onNodeWithText("Comments").assertExists()
        assertTrue(words(PlayerSamples.comments[0]))
        assertHasFocus()
        assertCalls()

        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter) // It has no replies.
        tv.compose.onNodeWithText("Comments").assertExists()
        tv.back()
        assertControls(focus = "comments")
        assertCalls("reading false")
    }

    @Test
    fun `Back right after OK, before the replies have shown, returns to the comments all the same`() {
        showComments()
        areThere(least = 4)
        tv.compose.mainClock.autoAdvance = false
        tv.press(Key.DirectionCenter)
        tv.back()
        tv.compose.mainClock.autoAdvance = true

        tv.compose.onNodeWithText("Comments").assertExists()
        assertHasFocus()
        assertCalls()
    }

    @Test
    fun `opened again they are as they were left, until another video plays`() {
        var asked = 0
        showComments { asked++; Page(PlayerSamples.comments, null) }
        areThere(least = 4)
        tv.press(Key.DirectionDown, times = 2)
        tv.back()
        later(1_000)

        pressOk()
        areThere()

        assertTrue(words(PlayerSamples.comments[2]))
        assertEquals(1, asked)
        change { it.copy(video = PlayerSamples.beach.video, about = it.about?.copy(comments = Pages { Page(listOf(one("Another")), null) })) }
        assertVideo()
        open("comments")
        areThere()
        said("Somebody, a day ago, Another")
    }

    @Test
    fun `a long comment fades at the pane's end, and is read to its own before the next`() {
        showComments { Page(listOf(PlayerSamples.longComment) + PlayerSamples.comments, null) }
        areThere(least = 2)
        tv.savePicture("a-long-comment")

        tv.press(Key.DirectionDown, times = 2)
        later(1_000)
        assertTrue(words(PlayerSamples.longComment))
        tv.savePicture("a-long-comment-read-on")
        // Its last line is clear of the fade over what follows.
        assertTrue(tv.drawn(Rect(1224f, 876f, 1856f, 920f), white).width > 400)
        // Right under the title the text that goes on is black.
        val under = tv.screen()
        assertTrue((1136 until 1856).all { x -> (208 until 212).all { y -> under[x, y].red < 0.1f } })

        tv.press(Key.DirectionDown)
        later(1_000)
        assertTrue(words(PlayerSamples.comments[0]))
    }

    @Test
    fun `until they come something moves, in the comments and in the replies`() {
        val gate = CompletableDeferred<Unit>()
        val replies = CompletableDeferred<Unit>()
        val answers = Replies("A reply", Pages { replies.await(); Page(PlayerSamples.replies, null) })
        showComments { gate.await(); Page(listOf(one("Hello").copy(replies = answers)), null) }
        assertThere("loading")
        assertHasFocus()

        tv.compose.runOnIdle { gate.complete(Unit) }
        areThere()
        assertGone("loading")
        assertFocused("comment list")

        tv.press(Key.DirectionCenter)
        assertThere("loading")
        assertHasFocus()
        tv.back()
        tv.compose.runOnIdle { replies.complete(Unit) }
        later(1_000)
        tv.compose.onNodeWithText("Comments").assertExists()
        assertFocused("comment list")
    }

    @Test
    fun `when they do not come it says so, as in draft 04, and asks again`() {
        var asked = 0
        val answers = Replies("", Pages { throw IOException("no way") })
        showComments { if (++asked == 1) throw IOException("no way") else Page(listOf(one("Hello").copy(replies = answers)), null) }
        tv.compose.onNodeWithText("The comments didn't load. Check the connection, or try again in a moment.").assertExists()
        assertFocused("says action")
        tv.savePicture("comments-did-not-come")

        tv.press(Key.DirectionCenter)
        areThere()
        assertEquals(2, asked)

        tv.press(Key.DirectionCenter)
        tv.compose.onNodeWithText("The replies didn't load. Check the connection, or try again in a moment.").assertExists()
        tv.compose.onNodeWithText("Replies").assertExists()
        tv.back()
        said("Somebody, a day ago, Hello, Replies")
    }

    @Test
    fun `a video nobody has written about says so`() {
        showComments { Page(emptyList(), null) }

        tv.compose.onNodeWithText("No comments yet.").assertExists()
        assertHasFocus()
        tv.back()
        assertControls(focus = "comments")
    }

    @Test
    fun `without a name there is the picture alone, in a white circle`() {
        showComments { Page(listOf(one("Hello", author = "")), null) }
        areThere()

        assertNear(Rect(1136f, 208f, 1216f, 288f), tv.drawn(Rect(1100f, 200f, 1900f, 300f), white))
        said("a day ago, Hello")
    }

    @Test
    fun `a long name gives way to the age`() {
        showComments { Page(listOf(one("Hello", author = "Somebody with a name that goes on and on for longer than there is room")), null) }
        areThere()

        val pill = tv.drawn(Rect(1100f, 200f, 1920f, 300f), white)
        val drawn = tv.drawn(Rect(pill.right + 4, 208f, 1920f, 288f)) { it.red > 0.3f }
        assertTrue(pill.width > 400 && drawn.right <= 1857f && drawn.left >= pill.right + 14, "$pill, $drawn")
    }

    @Test
    fun `another language reads from its own side`() {
        showComments { Page(listOf(one("مرحبا بالعالم")), null) }
        areThere()

        val drawn = tv.drawn(Rect(1136f, 300f, 1856f, 344f)) { it.red > 0.5f }
        assertTrue(drawn.right > 1830f && drawn.left > 1500f, "$drawn")
    }

    @Test
    fun `ten thousand letters are read like any other`() {
        showComments { Page(listOf(one("All night long. ".repeat(625))), null) }
        areThere()
        assertTrue(tv.drawn(pane, white).height > 600)
        tv.press(Key.DirectionDown, times = 3)
        later(1_000)
        assertTrue(tv.drawn(pane, white).height > 450) // It fades at both ends.
    }

    @Test
    fun `read aloud it is one thing, with all that a comment has`() {
        showComments()
        areThere(least = 4)

        said(PlayerSamples.comments[0].run { "$author, $age, $text, 1.2K likes, 24 replies" })
        assertTrue(cards().none { SemanticsProperties.Text in it.config || SemanticsProperties.ContentDescription in it.config })
    }
}
