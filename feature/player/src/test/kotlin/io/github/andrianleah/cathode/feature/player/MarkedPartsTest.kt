package io.github.andrianleah.cathode.feature.player

import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.FakePlayer
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Test
import kotlin.test.assertEquals

private const val LENGTH_S = 1_810

/** Which parts are skipped by themselves and which have a button, in the orders that the engine says things in. */
@OptIn(ExperimentalCoroutinesApi::class)
class MarkedPartsTest {
    private val test = TestScope()
    private val sample = PlayerSamples.video.copy(segments = PlayerSamples.segments)
    private val player = FakePlayer(sample, Progress())
    private var skips = SegmentKind.entries.toSet()
    private var aiming = false
    private val marked = MarkedParts(player, test.backgroundScope, { skips }, { aiming })

    private val intro = PlayerSamples.segments[0]
    private val sponsor = PlayerSamples.segments[1]
    private val outro = PlayerSamples.segments.last()

    private fun part(kind: SegmentKind, startS: Int, endS: Int) = Segment(kind, startS * 1_000L, endS * 1_000L)

    /** What the player says of itself is heard before it says more. */
    private fun says(what: () -> Unit) {
        what()
        test.runCurrent()
    }

    private fun change(how: (PlayerState) -> PlayerState) = says { player.state.update(how) }

    private fun phase(phase: Phase) = change { it.copy(phase = phase) }

    private fun parts(vararg parts: Segment) = change { it.copy(segments = parts.toList()) }

    private fun at(seconds: Double) = says { player.progress.value = Progress((seconds * 1_000).toLong(), LENGTH_S * 1_000L) }

    private fun at(seconds: Int) = at(seconds.toDouble())

    /** Read twice a second; stops where it was sent elsewhere, as the player would. */
    private fun plays(from: Double, to: Double, every: Double = 0.5) {
        var now = from
        while (now <= to && player.calls.isEmpty()) {
            at(now)
            now += every
        }
    }

    private fun plays(from: Int, to: Int) = plays(from.toDouble(), to.toDouble())

    private fun assertCalls(vararg expected: String) {
        assertEquals(expected.toList(), player.calls.toList())
        player.calls.clear()
    }

    /** Another video, as the bridge says it: the reading first, then the rest. */
    private fun opens(id: String, parts: List<Segment> = emptyList()) = says {
        player.progress.value = Progress()
        player.state.value = PlayerState(video = sample.video?.copy(id = id), segments = parts)
    }

    @Test
    fun `with nothing on, every part has its button and nothing is sought`() {
        skips = emptySet()
        for (part in PlayerSamples.segments) {
            plays(part.startMs / 1_000.0, part.startMs / 1_000.0 + 3)
            assertEquals(part, marked.offered)
        }
        assertEquals(null, marked.skipped)
        assertCalls()
    }

    @Test
    fun `only the kinds that are on are skipped`() {
        skips = setOf(SegmentKind.Sponsor)
        plays(0, 30)
        assertCalls()
        at(10)
        assertEquals(intro, marked.offered)

        plays(630, 650)
        assertCalls("seekTo 710000")
    }

    @Test
    fun `what is on counts from the next reading`() {
        skips = emptySet()
        plays(638, 642)
        assertEquals(sponsor, marked.offered)

        skips = setOf(SegmentKind.Sponsor)
        at(642.5)

        assertCalls("seekTo 710000")
        assertEquals(null, marked.offered)
    }

    @Test
    fun `a part that the video plays into is skipped once, and its button never shows`() {
        at(637)
        for (halves in 1_276..1_283) {
            at(halves / 2.0) // The jump does not show yet.
            assertEquals(null, marked.offered, "${halves / 2.0}")
        }
        assertCalls("seekTo 710000")

        plays(710, 720)
        assertEquals(null, marked.offered)
        assertCalls()
    }

    @Test
    fun `an intro is skipped when the parts come late`() {
        parts()
        plays(0, 3)

        parts(*PlayerSamples.segments.toTypedArray())

        assertEquals(null, marked.offered)
        assertCalls("seekTo 25000")
    }

    @Test
    fun `an intro waits for the video to play on, as the engine may yet go to where it was left`() {
        at(0)
        assertEquals(null, marked.offered)
        assertCalls()

        at(0.5)
        assertCalls("seekTo 25000")
    }

    @Test
    fun `an intro is skipped when the first reading comes a moment after the start`() {
        at(0.4)
        assertCalls()
        at(0.9)
        assertCalls("seekTo 25000")
    }

    @Test
    fun `a video that opens inside a part has its button`() {
        plays(650, 660)
        assertEquals(sponsor, marked.offered)
        assertCalls()
    }

    /** What the engine says as a video opens where it was left, a second into its outro; the parts come at any moment. */
    @Test
    fun `a video that opens just inside its outro is never thrown to its end, whatever comes first`() {
        val readings = listOf(null, 0.0, 0.0, 1_721.0, 1_721.0, 1_721.5, 1_722.0, 1_722.5)
        for (partsCome in readings.indices) for (playsFrom in readings.indices) for (lengthOnly in listOf(false, true)) {
            opens("$partsCome $playsFrom $lengthOnly")
            readings.forEachIndexed { step, seconds ->
                if (step == partsCome) change { it.copy(segments = PlayerSamples.segments) }
                if (step == playsFrom) phase(Phase.Playing)
                if (seconds != null && !(lengthOnly && seconds == 0.0)) at(seconds)
            }
            plays(1_723, 1_730)

            assertEquals(outro, marked.offered, "parts at $partsCome, playing at $playsFrom")
            assertCalls()
        }
    }

    @Test
    fun `nor when it has already played on from its start before the engine goes there`() {
        parts()
        plays(0, 2)
        at(1_721)
        parts(*PlayerSamples.segments.toTypedArray())
        plays(1_721, 1_730)

        assertEquals(outro, marked.offered)
        assertCalls()
    }

    @Test
    fun `nor when the same video opens again there, as the engine mends an error`() {
        skips = setOf(SegmentKind.Outro)
        plays(1_000, 1_010)
        at(1_725)
        plays(1_725, 1_728)
        assertEquals(outro, marked.offered)

        phase(Phase.Loading)
        says { player.progress.value = Progress() }
        assertEquals(null, marked.offered)
        at(0)
        phase(Phase.Playing)
        at(1_721)
        plays(1_721, 1_730)

        assertEquals(outro, marked.offered)
        assertCalls()
    }

    @Test
    fun `opened again just inside a part, it has its button`() {
        plays(600, 610)
        phase(Phase.Loading)
        says { player.progress.value = Progress() }
        phase(Phase.Playing)
        plays(641, 645)

        assertEquals(sponsor, marked.offered)
        assertCalls()
    }

    @Test
    fun `a jump into the middle of a part has the button, one to its start skips it`() {
        plays(100, 102)
        at(660)
        plays(660, 670)
        assertEquals(sponsor, marked.offered)
        assertCalls()

        at(641)
        assertEquals(null, marked.offered)
        at(641.5)
        assertCalls("seekTo 710000")
    }

    @Test
    fun `a jump just inside what runs to the end has the button`() {
        plays(100, 102)
        at(1_721)
        plays(1_721, 1_730)

        assertEquals(outro, marked.offered)
        assertCalls()
    }

    @Test
    fun `a jump to before a part skips it as the video gets there`() {
        plays(100, 102)
        at(630)
        plays(630, 650)
        assertCalls("seekTo 710000")
    }

    @Test
    fun `at double speed, readings a second apart are no jump`() {
        change { it.copy(speed = 2f) }
        plays(620.5, 660.0, every = 2.0)
        assertCalls("seekTo 710000")
    }

    @Test
    fun `a reading that comes late is taken for a jump, and never ends the video`() {
        plays(1_715, 1_718)
        at(1_722)
        plays(1_722, 1_725)

        assertEquals(outro, marked.offered)
        assertCalls()
    }

    @Test
    fun `gone back to, a part that was skipped plays with its button`() {
        plays(630, 650)
        assertCalls("seekTo 710000")
        at(710)

        plays(630, 645)

        assertEquals(sponsor, marked.offered)
        assertCalls()
        at(700)
        assertEquals(sponsor, marked.offered)
    }

    @Test
    fun `gone back to from the next video, an outro that was skipped plays with its button`() {
        plays(1_715, 1_725)
        assertCalls("seekTo 1810000")
        opens("another")
        phase(Phase.Playing)
        plays(0, 3)

        opens(checkNotNull(sample.video).id, PlayerSamples.segments)
        phase(Phase.Playing)
        skips = setOf(SegmentKind.Outro)
        plays(0, 3)
        plays(1_700, 1_725)

        assertCalls()
        assertEquals(outro, marked.offered)
    }

    @Test
    fun `a part too short for a button is skipped if its kind is on, and otherwise nobody hears of it`() {
        val reminder = part(SegmentKind.Reminder, 190, 194)
        parts(reminder)
        skips = emptySet()
        plays(185, 196)
        assertCalls()

        skips = setOf(SegmentKind.Reminder)
        at(185)
        plays(185, 192)
        assertCalls("seekTo 194000")
        assertEquals(reminder, marked.skipped)
        at(194)
        at(192)
        assertEquals(null, marked.offered)
    }

    @Test
    fun `nor does it hide the button of the part around it`() {
        val around = part(SegmentKind.Sponsor, 180, 220)
        parts(around, part(SegmentKind.Reminder, 190, 194))
        skips = emptySet()
        plays(178, 192)
        assertEquals(around, marked.offered)
    }

    @Test
    fun `what was skipped in one video is skipped in another too`() {
        plays(630, 650)
        assertCalls("seekTo 710000")

        opens("another", PlayerSamples.segments)
        phase(Phase.Playing)
        plays(630, 650)

        assertCalls("seekTo 710000")
    }

    @Test
    fun `parts that overlap, touch or are three seconds apart are one jump`() {
        parts(
            part(SegmentKind.Intro, 100, 120), part(SegmentKind.Sponsor, 110, 130), part(SegmentKind.Recap, 130, 140),
            part(SegmentKind.Reminder, 143, 150), part(SegmentKind.SelfPromotion, 154, 160),
        )
        plays(98, 105)
        assertCalls("seekTo 150000")
        assertEquals(SegmentKind.Intro, marked.skipped?.kind)

        plays(150, 156)
        assertCalls("seekTo 160000")
        assertEquals(SegmentKind.SelfPromotion, marked.skipped?.kind)
    }

    @Test
    fun `one that is off ends the jump, and has its button`() {
        skips = setOf(SegmentKind.Sponsor)
        val promotion = part(SegmentKind.SelfPromotion, 700, 730)
        parts(sponsor, promotion)
        plays(638, 645)
        assertCalls("seekTo 710000")

        at(710)
        assertEquals(promotion, marked.offered)
    }

    @Test
    fun `a jump does not take along a part that the video is in the middle of`() {
        parts(part(SegmentKind.Outro, 1_700, LENGTH_S), part(SegmentKind.Sponsor, 1_750, 1_790))
        plays(100, 102)
        plays(1_740, 1_755)
        assertCalls("seekTo 1790000")

        at(1_790)
        plays(1_790, 1_792)
        assertEquals(SegmentKind.Outro, marked.offered?.kind)
        assertCalls()
    }

    @Test
    fun `one that runs to the end ends the video, whose last half second offers nothing`() {
        parts(part(SegmentKind.Outro, 1_720, LENGTH_S - 1), part(SegmentKind.Recap, 1_800, LENGTH_S + 1))
        skips = setOf(SegmentKind.Outro)
        plays(1_715, 1_725)
        assertCalls("seekTo 1810000")

        for (seconds in listOf(1_810.0, 1_809.5, 1_809.9, 1_810.0)) {
            at(seconds)
            assertEquals(null, marked.offered)
        }
        assertCalls()
    }

    @Test
    fun `gone back to from the end, the outro plays with its button`() {
        plays(1_715, 1_725)
        assertCalls("seekTo 1810000")
        at(1_810)
        phase(Phase.Paused)

        at(1_700)
        phase(Phase.Playing)
        plays(1_700, 1_730)

        assertEquals(outro, marked.offered)
        assertCalls()
    }

    @Test
    fun `while the video does not play nothing is skipped, and then it is`() {
        for (still in listOf(Phase.Paused, Phase.Loading)) {
            opens("$still", PlayerSamples.segments)
            phase(Phase.Playing)
            plays(637, 639)
            phase(still)
            at(640.2)
            assertEquals(null, marked.offered)
            assertCalls()

            phase(Phase.Playing)
            assertCalls("seekTo 710000")
        }
    }

    @Test
    fun `while you aim nothing is skipped, and then it is`() {
        aiming = true
        plays(638, 645)
        assertEquals(null, marked.offered)
        assertCalls()

        aiming = false
        at(645.5)
        assertCalls("seekTo 710000")
    }

    @Test
    fun `a new video is sent nowhere by the parts of the one before`() {
        plays(650, 660)

        // Between the two things that the bridge says, whoever hears them at once is here.
        says { player.progress.value = Progress() }
        assertEquals(null, marked.offered)
        opens("another")
        at(0)
        phase(Phase.Playing)
        plays(0, 30)

        assertEquals(null, marked.offered)
        assertCalls()
    }

    @Test
    fun `it says for three seconds what it has skipped, then no more`() {
        plays(638, 645)
        assertEquals(sponsor, marked.skipped)
        test.advanceTimeBy(2_999)
        assertEquals(sponsor, marked.skipped)
        test.advanceTimeBy(2)
        assertEquals(null, marked.skipped)
    }

    @Test
    fun `each skip has its own three seconds, and another video none`() {
        plays(638, 645)
        test.advanceTimeBy(2_000)
        player.calls.clear()
        plays(1_105, 1_115)
        test.advanceTimeBy(2_000)
        assertEquals(SegmentKind.SelfPromotion, marked.skipped?.kind)

        opens("another")
        assertEquals(null, marked.skipped)
    }
}
