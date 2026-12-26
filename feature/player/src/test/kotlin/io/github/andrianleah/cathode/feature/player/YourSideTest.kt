package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.YourSide
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isAbout
import org.junit.Test
import kotlin.test.assertTrue

/** Subscribe, like and dislike among the controls: they are there once it is known how you stand with the video. */
class YourSideTest : PlayerScreenTest() {
    private val stranger = YourSide(subscribed = false, Opinion.None)
    private val fan = YourSide(subscribed = true, Opinion.Liked)

    /** The controls over the drawings' video, with Play under the focus. */
    private fun showControls(yours: YourSide?) {
        player.state.value = PlayerSamples.beach.copy(yours = yours)
        player.progress.value = PlayerSamples.beachProgress
        showPicture("beach-noon")
        pressOk()
    }

    private fun stand(yours: YourSide?) = change { it.copy(yours = yours) }

    private fun describes(tag: String, words: String) = tv.compose.onNodeWithTag(tag).assertContentDescriptionEquals(words)

    @Test
    fun `everything stands where it is drawn`() {
        showControls(stranger)
        assertNear(Rect(409f, 912f, 613f, 992f), tv.bounds("subscribe"), px = 2f)
        assertNear(tv.bounds("subscribe"), tv.drawn(tv.bounds("subscribe")) { it.isAbout(SysColor.primary) })
        assertNear(Rect(1224f, 912f, 1304f, 992f), tv.bounds("like"))
        assertNear(Rect(1328f, 912f, 1408f, 992f), tv.bounds("dislike"))
        assertNear(Rect(1432f, 912f, 1512f, 992f), tv.bounds("comments"))
        assertNear(Rect(1536f, 912f, 1616f, 992f), tv.bounds("save"))
        assertNear(Rect(1640f, 912f, 1720f, 992f), tv.bounds("captions"))
        assertNear(Rect(1744f, 912f, 1824f, 992f), tv.bounds("settings"))
        assertNear(Rect(904f, 896f, 1016f, 1008f), tv.bounds("play"))

        stand(fan)
        assertNear(Rect(409f, 912f, 631f, 992f), tv.bounds("subscribe"), px = 2f)
        listOf("subscribe", "like").forEach { tag ->
            assertNear(tv.bounds(tag), tv.drawn(tv.bounds(tag)) { it.isAbout(SysColor.primaryContainer) })
        }
    }

    @Test
    fun `Subscribe is the last at the left, and takes back what it did`() {
        showControls(stranger)
        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("subscribe")
        pressOk()
        assertCalls("setSubscribed true")

        stand(stranger.copy(subscribed = true))
        assertFocused("subscribe")
        pressOk()
        assertCalls("setSubscribed false")
    }

    @Test
    fun `one of like and dislike is on, and OK on that takes it back`() {
        showControls(stranger)
        describes("like", "Like")
        describes("dislike", "Dislike")
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("like")
        pressOk()
        assertCalls("setOpinion Liked")

        stand(stranger.copy(opinion = Opinion.Liked))
        assertFocused("like")
        describes("like", "Take back your like")
        pressOk()
        tv.press(Key.DirectionRight)
        assertFocused("dislike")
        pressOk()
        assertCalls("setOpinion None", "setOpinion Disliked")

        stand(stranger.copy(opinion = Opinion.Disliked))
        describes("like", "Like")
        describes("dislike", "Take back your dislike")
        pressOk()
        assertCalls("setOpinion None")
        tv.press(Key.DirectionRight)
        assertFocused("comments")
    }

    @Test
    fun `with nobody signed in they are not there`() {
        showControls(null)
        assertGone("subscribe", "like", "dislike", "save")
        assertNear(Rect(1536f, 912f, 1616f, 992f), tv.bounds("comments"))
        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("description")
        tv.press(Key.DirectionRight, times = 4)
        assertFocused("comments")
        tv.press(Key.DirectionRight)
        assertFocused("captions")
    }

    @Test
    fun `their coming and going leaves the focus where it is`() {
        showControls(null)
        assertFocused("play")
        stand(stranger)
        assertFocused("play")
        stand(null)

        goTo("captions")
        stand(fan)
        assertFocused("captions")
        stand(null)
        assertFocused("captions")
    }

    @Test
    fun `when the one with the focus goes, Play has it`() {
        for ((tag, key) in mapOf("subscribe" to Key.DirectionLeft, "like" to Key.DirectionRight)) {
            if (tag == "subscribe") showControls(fan) else stand(fan)
            tv.press(key, times = 2)
            assertFocused(tag)

            stand(null)

            assertFocused("play")
        }
    }

    @Test
    fun `the bookmark is filled, on deep red, while the video is in one of your playlists`() {
        showControls(stranger)
        assertTrue(runCatching { tv.drawn(tv.bounds("save")) { it.isAbout(SysColor.primaryContainer) } }.isFailure)

        change { it.copy(saved = true) }

        assertNear(tv.bounds("save"), tv.drawn(tv.bounds("save")) { it.isAbout(SysColor.primaryContainer) })
        describes("save", "Save to a playlist")
    }

    @Test
    fun `saved, and without comments, is draft 07`() {
        showControls(fan.copy(opinion = Opinion.None))
        change { it.copy(saved = true, about = it.about?.copy(comments = null)) }
        tv.savePicture("controls-saved")
    }

    @Test
    fun `nobody signed in is draft 08`() {
        showControls(null)
        tv.savePicture("controls-signed-out")
    }

    @Test
    fun `not subscribed is as drawn`() {
        showControls(stranger)
        tv.savePicture("player-not-subscribed")
    }

    @Test
    fun `subscribed and liked is as drawn`() {
        showControls(fan)
        tv.press(Key.DirectionRight, times = 2)
        assertFocused("like")
        tv.savePicture("player-subscribed-and-liked")
    }
}
