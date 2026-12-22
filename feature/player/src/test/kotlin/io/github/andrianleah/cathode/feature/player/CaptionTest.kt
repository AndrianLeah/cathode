package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.input.key.Key
import kotlin.test.assertEquals
import org.junit.Test

class CaptionTest : PlayerScreenTest() {
    private fun say(text: String) = tv.compose.runOnIdle { player.caption.value = text }

    @Test
    fun `what is said stands in the middle, over the bottom of the screen`() {
        show()
        assertGone("caption")
        say("The sky began to move.")

        val box = tv.bounds("caption")
        assertEquals(984f, box.bottom)
        assertEquals(960f, box.center.x, 1f)
        assertEquals(68f + 16f, box.height)

        say("The sky\nbegan to move.")
        assertEquals(984f, tv.bounds("caption").bottom)
        assertEquals(68f * 2 + 16f, tv.bounds("caption").height)
        say("")
        assertGone("caption")
    }

    @Test
    fun `with the controls on it stands over the bar`() {
        show()
        say("The sky began to move.")
        pressOk()
        assertEquals(tv.bounds("bar").top - 24f, tv.bounds("caption").bottom, 1f)

        later(3_000)
        assertVideo()
        assertEquals(984f, tv.bounds("caption").bottom)
    }

    @Test
    fun `while chapters or videos stand there it is not`() {
        show()
        say("The sky began to move.")
        tv.press(Key.DirectionRight)
        assertGone("caption")
        tv.back()
        assertThere("caption")

        pressOk()
        tv.press(Key.DirectionDown)
        assertUpNext()
        assertGone("caption")
    }

    @Test
    fun `beside a pane it stands on the video, smaller`() {
        show()
        say("The sky began to move.")
        openCaptions()

        val box = tv.bounds("caption")
        assertEquals(663f - 32f, box.bottom, 1f)
        assertEquals(568f, box.center.x, 1f)
        assertEquals(48f + 16f, box.height, 1f)
    }

    @Test
    fun `captions on the video are their drawing`() {
        showPicture("aurora-lake")
        say("And that is when the whole sky began to move.")
        tv.savePicture("captions-on-the-video")
    }
}
