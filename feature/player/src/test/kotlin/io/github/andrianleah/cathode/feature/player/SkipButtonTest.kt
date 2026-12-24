package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import kotlin.test.assertEquals
import org.junit.Test

class SkipButtonTest : PlayerScreenTest() {
    init {
        player.state.value = player.state.value.copy(segments = PlayerSamples.segments)
    }

    private fun at(seconds: Int) = tv.compose.runOnIdle {
        player.progress.value = player.progress.value.copy(positionMs = seconds * 1_000L)
    }

    private fun assertOffered(label: String) {
        tv.compose.onNodeWithText(label).assertExists()
        assertFocused("skip")
    }

    private fun assertNotOffered() {
        assertGone("skip")
        assertHasFocus()
    }

    @Test
    fun `in a sponsor its button has the focus, and OK goes past it`() {
        show()
        assertNotOffered()
        at(640)
        assertOffered("Skip sponsor")
        assertNear(Rect(1471f, 904f, 1824f, 1016f), tv.bounds("skip"), px = 3f)

        pressOk()

        assertCalls("seekTo 710000")
        assertVideo()
        at(710)
        assertNotOffered()
    }

    @Test
    fun `it goes when the part ends, and comes again when you go back into it`() {
        show()
        at(700)
        assertOffered("Skip sponsor")
        at(710)
        assertNotOffered()
        assertCalls()

        at(650)
        assertOffered("Skip sponsor")
    }

    @Test
    fun `it is not there while anything else is`() {
        show()
        at(650)
        tv.press(Key.DirectionUp)
        assertControls()
        assertGone("skip")
        tv.back()
        assertOffered("Skip sponsor")

        tv.press(Key.DirectionRight)
        assertSeeking()
        assertGone("skip")
        tv.back()
        assertOffered("Skip sponsor")
        assertCalls()

        change { it.copy(phase = Phase.Failed("Gone.")) }
        later(1_500)
        assertGone("skip")
    }

    @Test
    fun `where one part lies in another, the inner one goes first`() {
        change {
            it.copy(segments = listOf(Segment(SegmentKind.Intro, 0, 60_000), Segment(SegmentKind.Sponsor, 20_000, 40_000)))
        }
        show()
        at(30)
        pressOk()
        assertCalls("seekTo 40000")
        at(40)
        assertOffered("Skip intro")
    }

    @Test
    fun `one that runs to the end goes to the next video`() {
        show()
        at(1_750)
        assertOffered("Skip outro")
        pressOk()
        assertCalls("next")
    }

    @Test
    fun `the end is close enough, as those who mark the parts do not agree on it with the video`() {
        change { it.copy(segments = listOf(Segment(SegmentKind.Outro, 1_720_000, 1_809_200))) }
        show()
        at(1_750)
        pressOk()
        assertCalls("next")

        change { it.copy(segments = listOf(Segment(SegmentKind.Outro, 1_720_000, 1_800_000))) }
        pressOk()
        assertCalls("seekTo 1800000")
    }

    @Test
    fun `each part has its own words`() {
        show()
        val labels = listOf(
            "Skip sponsor", "Skip self-promotion", "Skip intro", "Skip outro", "Skip reminder", "Skip recap", "Skip to the music",
        )
        assertEquals(labels.size, SegmentKind.entries.size)
        SegmentKind.entries.zip(labels).forEach { (kind, label) ->
            change { it.copy(segments = listOf(Segment(kind, 600_000, 800_000))) }
            assertOffered(label)
        }
    }

    @Test
    fun `what is said stands over it`() {
        show()
        at(650)
        tv.compose.runOnIdle { player.caption.value = "The sky began to move." }
        assertEquals(880f, tv.bounds("caption").bottom)
        at(720)
        assertEquals(984f, tv.bounds("caption").bottom)
    }

    /** Plays into the sponsor, which is skipped. */
    private fun skipSponsor() {
        skips = setOf(SegmentKind.Sponsor)
        at(639)
        at(640)
        assertCalls("seekTo 710000")
        at(710)
    }

    @Test
    fun `a part skipped by itself says so for three seconds, and leaves the focus where it was`() {
        show()
        skipSponsor()
        assertGone("skip")
        tv.compose.onNodeWithText("Skipped · Sponsor").assertExists()
        assertNear(Rect(1442f, 920f, 1824f, 1000f), tv.bounds("skipped"), px = 6f)
        assertHasFocus()
        assertEquals(0, tv.compose.onAllNodes(isFocused() and hasTestTag("skipped")).fetchSemanticsNodes().size)

        later(3_500)
        assertGone("skipped")
        assertHasFocus()
    }

    @Test
    fun `OK brings the controls as always, and what was skipped is no longer said`() {
        show()
        skipSponsor()
        pressOk()
        assertControls()
        later(500)
        assertGone("skipped")
    }

    @Test
    fun `after a skip, the button of the next part takes the place of the note`() {
        change { it.copy(segments = listOf(Segment(SegmentKind.Sponsor, 640_000, 710_000), Segment(SegmentKind.Recap, 710_000, 730_000))) }
        show()
        skipSponsor()
        later(500)
        assertOffered("Skip recap")
        assertGone("skipped")
    }

    @Test
    fun `what is said stands over the note too`() {
        show()
        skipSponsor()
        tv.compose.runOnIdle { player.caption.value = "The sky began to move." }
        assertEquals(880f, tv.bounds("caption").bottom)
        later(3_500)
        assertEquals(984f, tv.bounds("caption").bottom)
    }

    @Test
    fun `the note is made ahead, and only where a part is to be skipped`() {
        fun made() = tv.compose.onAllNodesWithTag("skipped", useUnmergedTree = true).fetchSemanticsNodes().map { it.id }
        skips = setOf(SegmentKind.Sponsor)
        change { it.copy(segments = emptyList()) }
        show()
        assertEquals(emptyList(), made())
        change { it.copy(segments = PlayerSamples.segments) }
        later(1_500)
        val ready = made()
        assertEquals(1, ready.size)
        assertGone("skipped")

        skipSponsor()
        assertThere("skipped")
        assertEquals(ready, made())
    }

    @Test
    fun `the note is draft 09`() {
        showPicture("aurora-lake")
        skipSponsor()
        tv.savePicture("09-the-player-has-skipped-a-part")
    }

    @Test
    fun `it is drawing 15`() {
        showPicture("aurora-lake")
        at(650)
        tv.savePicture("skip")
    }
}
