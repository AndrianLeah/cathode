package io.github.andrianleah.cathode.feature.player

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakePlayer
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import java.util.Locale
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.update
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What every test of the player's screen starts from: the drawings' video, which plays, and nothing over it. */
@RunWith(RobolectricTestRunner::class)
abstract class PlayerScreenTest {
    @get:Rule val tv = TvRule()

    protected val player = FakePlayer()
    protected val connection = FakeConnection()

    /** In front, until a test says otherwise. */
    private val activity = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    /** What Cathode speaks. */
    protected var speaks by mutableStateOf(Locale.ENGLISH)
    /** How large its cards are. */
    protected var cards by mutableStateOf(CardSize.Default)
    protected var leaves = 0
    protected val channels = mutableListOf<Channel>()

    /** The kinds of part that are skipped by themselves. */
    protected var skips = emptySet<SegmentKind>()

    /** The video has played [forMs], by default for so long that what may come over it is ready. */
    protected fun show(forMs: Long = 2_200, video: @Composable (Modifier) -> Unit = { Box(it.background(Color.DarkGray)) }) {
        inFront(true)
        tv.show {
            CathodeTheme {
                WithLanguage(speaks) {
                    CompositionLocalProvider(LocalLifecycleOwner provides activity, LocalCardSize provides cards) {
                        PlayerScreen(player, connection, onLeave = { leaves++ }, onChannel = { channels += it }, skips = { skips }) {
                            video(it.testTag("video"))
                        }
                    }
                }
            }
        }
        later(forMs)
    }

    /** Whether the player is what the TV shows, or it was left with Home. */
    protected fun inFront(front: Boolean) = tv.compose.runOnUiThread {
        activity.lifecycle.currentState = if (front) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
    }

    /** With a sample video's picture in the video's place, as the drawings have it. */
    protected fun showPicture(name: String) {
        val picture = BitmapFactory.decodeFile(Samples.wholePicture(name).path).asImageBitmap()
        show { Image(picture, contentDescription = null, it, contentScale = ContentScale.Crop) }
    }

    protected fun change(how: (PlayerState) -> PlayerState) = tv.compose.runOnIdle { player.state.update(how) }

    protected fun later(ms: Long) {
        tv.compose.mainClock.advanceTimeBy(ms)
        tv.compose.waitForIdle()
    }

    protected fun calls() = tv.compose.runOnIdle { player.calls.toList().also { player.calls.clear() } }

    protected fun assertCalls(vararg expected: String) = assertEquals(expected.toList(), calls())

    protected fun assertFocused(tag: String) = tv.compose.onNodeWithTag(tag).assertIsFocused()

    protected fun assertThere(vararg tags: String) = tags.forEach { assertEquals(1, tv.placed(hasTestTag(it)).size, it) }

    protected fun assertGone(vararg tags: String) = tags.forEach { assertEquals(0, tv.placed(hasTestTag(it)).size, it) }

    // What shows, by what only that has.

    protected fun assertVideo() = assertGone("video title", "bar", "play", "captions", "settings", "message title")

    protected fun assertControls(focus: String = "play") {
        assertThere("video title", "bar", "channel button", "description", "previous", "play", "next", "captions", "settings")
        assertFocused(focus)
    }

    protected fun assertSeeking() {
        assertThere("bar")
        assertGone("video title", "play")
        assertEquals(924f, tv.bounds("bar").top, 1f)
    }

    protected fun assertUpNext() {
        assertThere("video title")
        assertGone("bar", "play")
    }

    /** Goes along the controls to the button tagged [tag]. */
    protected fun goTo(tag: String) {
        val to = tv.bounds(tag).center.x
        fun at() = tv.compose.onNode(isFocused()).fetchSemanticsNode().boundsInRoot.center.x
        for (step in 1..12) if (abs(at() - to) > 8) tv.press(if (to < at()) Key.DirectionLeft else Key.DirectionRight)
        assertFocused(tag)
    }

    /** From the video alone, by the button tagged [tag]; the player hears that something is read. */
    protected fun open(tag: String) {
        pressOk()
        goTo(tag)
        pressOk()
        assertEquals("reading true", calls().last())
    }

    protected fun openSettings() = open("settings")

    protected fun openCaptions() = open("captions")

    protected fun assertPane(tag: String) {
        assertThere(tag, "video title", "bar")
        assertGone("play")
    }

    /** The screen never loses the focus: a key would be lost with it. */
    protected fun assertHasFocus() = tv.compose.onAllNodes(isFocused()).assertCountEquals(1)

    protected fun pressOk() = tv.press(Key.DirectionCenter)
}
