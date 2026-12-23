package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.YourSide
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Test
import kotlin.test.assertEquals

/** Drawing 22's channel beside the video, where the drawing has it, in px. */
class ChannelPaneTest : PlayerScreenTest() {
    private fun showChannel(yours: YourSide? = YourSide(subscribed = true, Opinion.None)) {
        player.state.value = PlayerSamples.video.copy(yours = yours)
        show()
        open("channel button")
    }

    private fun says(tag: String, words: String) = tv.compose.onNodeWithTag(tag).assertTextEquals(words).let { }

    @Test
    fun `it stands where the drawing has it, with the focus on Go to channel`() {
        showChannel()

        assertFocused("go to channel")
        assertNear(Rect(1136f, 96f, 1328f, 288f), tv.bounds("channel's picture"))
        assertNear(Rect(1136f, 476f, 1393f, 556f), tv.bounds("go to channel"), px = 3f)
        assertNear(Rect(1409f, 476f, 1631f, 556f), tv.bounds("channel's subscribe"), px = 3f)
        says("channel's name", "Polar Notes")
        says("channel's subscribers", "1.2M subscribers")
        tv.savePicture("channel-card")
    }

    @Test
    fun `Subscribe does what the one among the controls does`() {
        showChannel()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionCenter)
        assertCalls("setSubscribed false")

        change { it.copy(yours = it.yours?.copy(subscribed = false)) }

        says("channel's subscribe", "Subscribe")
        assertFocused("channel's subscribe")
        tv.press(Key.DirectionCenter)
        assertCalls("setSubscribed true")
        tv.press(Key.DirectionLeft)
        assertFocused("go to channel")
        tv.savePicture("channel-card-not-subscribed")
    }

    @Test
    fun `without an account there is no Subscribe`() {
        showChannel(yours = null)

        assertGone("channel's subscribe")
        assertFocused("go to channel")
    }

    @Test
    fun `a channel that hides how many subscribe has no line for them`() {
        showChannel()
        change { it.copy(about = it.about?.run { copy(channel = channel?.copy(subscribers = "")) }) }

        assertGone("channel's subscribers")
        assertNear(Rect(1136f, 432f, 1393f, 512f), tv.bounds("go to channel"), px = 3f)
    }

    @Test
    fun `Go to channel opens its page`() {
        showChannel()

        tv.press(Key.DirectionCenter)

        assertEquals(listOf(PlayerSamples.video.about?.channel), channels)
    }

    @Test
    fun `a video whose channel is no longer known has no card`() {
        showChannel()

        change { it.copy(about = it.about?.copy(channel = null)) }

        assertGone("channel's name")
        assertHasFocus()
        tv.back()
        assertControls()
    }
}
