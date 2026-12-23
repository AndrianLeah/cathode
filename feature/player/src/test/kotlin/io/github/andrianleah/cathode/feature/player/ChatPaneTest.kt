package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.ChatMessage
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import kotlinx.coroutines.flow.MutableSharedFlow
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Drawing 21's live chat beside the stream, where the drawing has it, in px. */
class ChatPaneTest : PlayerScreenTest() {
    private val chat = MutableSharedFlow<ChatMessage>(extraBufferCapacity = 100)

    private fun showChat() {
        player.state.value = PlayerSamples.live.run { copy(about = about?.copy(chat = chat)) }
        player.progress.value = PlayerSamples.liveProgress
        show()
        open("comments")
    }

    private fun write(vararg messages: ChatMessage) = tv.compose.runOnIdle { messages.forEach { assertTrue(chat.tryEmit(it)) } }

    /** Waits for as many, which are laid out on a thread of their own. */
    private fun areThere(count: Int) = tv.compose.waitUntil(5_000) { messages().size == count }.also { later(1_000) }

    /** From the oldest: the pane places them from the newest up. */
    private fun messages() = tv.placed(hasTestTag("message")).sortedBy { it.positionInRoot.y }

    private fun said(words: String) = tv.compose.onNodeWithTag("messages").assertContentDescriptionEquals(words).let { }

    private fun message(id: Int) = ChatMessage("n$id", "Somebody", null, "Message $id")

    @Test
    fun `everything stands where the drawing has it`() {
        showChat()
        write(message(1), message(2), *PlayerSamples.chat.toTypedArray())
        areThere(9) // The first is out of sight.

        assertEquals(listOf(232f, 328f, 424f, 520f, 616f, 712f, 848f, 944f), messages().takeLast(8).map { it.positionInRoot.y })
        assertNear(Rect(1200f, 985f, 1635f, 1013f), tv.drawn(Rect(1196f, 980f, 1900f, 1020f)) { it.red > 0.5f }, px = 4f)
        // The oldest fades under the title.
        val screen = tv.screen()
        val name = (1196 until 1400).flatMap { x -> (236 until 262).map { y -> screen[x, y].red } }.max()
        assertTrue(name in 0.05f..0.45f, "$name")
        tv.savePicture("live-chat")
    }

    /** All in one frame they would hold it, and with it the video, which may still be on its way to the side. */
    @Test
    fun `the first ones are made one with each frame, from the newest up, each in its place`() {
        showChat()
        tv.compose.mainClock.autoAdvance = false
        write(*PlayerSamples.chat.toTypedArray())

        val made = mutableListOf(emptyList<Float>())
        val end = System.currentTimeMillis() + 5_000
        while (made.last().size < 8 && System.currentTimeMillis() < end) {
            tv.compose.mainClock.advanceTimeByFrame()
            Thread.sleep(5) // They are laid out on a thread of their own.
            val now = messages().map { it.positionInRoot.y }
            if (now != made.last()) made += now
        }

        assertEquals((0..8).toList(), made.map { it.size })
        for (some in made) assertEquals(made.last().takeLast(some.size), some)
    }

    @Test
    fun `a new message comes in at the bottom, and all go up together`() {
        showChat()
        write(message(1), message(2))
        areThere(2)
        val before = messages().map { it.positionInRoot.y }

        write(message(3))
        areThere(3)

        assertEquals(before.map { it - 96 } + before.last(), messages().map { it.positionInRoot.y })
        said("Somebody, Message 3")
    }

    @Test
    fun `until somebody writes something moves, and after eight seconds it says so, as in draft 06`() {
        showChat()
        assertThere("loading")
        assertHasFocus()

        later(8_000)
        assertGone("loading")
        tv.compose.onNodeWithText("Nothing yet. What people write shows here.").assertExists()
        assertHasFocus()
        tv.savePicture("live-chat-quiet")

        write(message(1))
        areThere(1)
        tv.compose.onNodeWithText("Nothing yet. What people write shows here.").assertDoesNotExist()
        assertFocused("messages")
    }

    @Test
    fun `no key does anything but Back, which leaves, and nobody listens any longer`() {
        showChat()
        write(*PlayerSamples.chat.toTypedArray())
        areThere(8)
        val before = messages().map { it.positionInRoot }
        for (key in listOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter)) tv.press(key)
        later(1_000)
        assertFocused("messages")
        assertEquals(before, messages().map { it.positionInRoot })
        assertCalls()
        assertEquals(1, chat.subscriptionCount.value)

        tv.back()
        later(1_000)
        assertControls(focus = "comments")
        assertCalls("reading false")
        assertEquals(0, chat.subscriptionCount.value)

        pressOk()
        write(message(9))
        areThere(1)
        said("Somebody, Message 9")
    }

    @Test
    fun `read aloud it is one thing, with the last message only`() {
        showChat()
        write(*PlayerSamples.chat.toTypedArray())
        areThere(8)

        said(PlayerSamples.chat.last().run { "$author, $text" })
        assertTrue(messages().none { SemanticsProperties.Text in it.config || SemanticsProperties.ContentDescription in it.config })
        assertEquals(SysColor.surface, tv.colorAt(Offset(1168f, 1040f)))
    }
}
