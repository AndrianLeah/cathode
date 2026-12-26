package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val MINUTE = 60_000L

/** Drawing 11's video, 11:06 into 30:10, and where its chapters begin. */
private const val POSITION = 11 * MINUTE + 6_000
private const val DURATION = 30 * MINUTE + 10_000
private val EDGES = listOf(0f, 298f / 1810, 871f / 1810, 1307f / 1810)

/** The marked parts of the drawing "Player — marked parts". */
private val MARKS = listOf(
    mark(0, 25, SegmentKind.Intro), mark(640, 710, SegmentKind.Sponsor), mark(1110, 1150, SegmentKind.SelfPromotion),
    mark(1220, 1240, SegmentKind.Reminder), mark(1720, 1810, SegmentKind.Outro),
)

private fun mark(start: Int, end: Int, kind: SegmentKind) = Mark(start / 1810f, end / 1810f, kind)

@RunWith(RobolectricTestRunner::class)
class SeekBarTest {
    @get:Rule val tv = TvRule()

    private fun show(
        position: () -> Float,
        edges: List<Float> = EDGES,
        handle: Boolean = false,
        loaded: () -> Float = { 0f },
        marks: List<Mark> = emptyList(),
    ) = tv.show { CathodeTheme { SeekBar(position, loaded, edges, marks, handle, Modifier.width(Size.player).testTag("bar")) } }

    private fun showTimes(
        position: () -> Long,
        duration: Long = DURATION,
        live: Boolean = false,
    ) = tv.show { CathodeTheme { SeekTimes(position, duration, live, Modifier.width(Size.player).testTag("times")) } }

    private fun showBetween(
        position: () -> Long,
        duration: () -> Long,
        handle: () -> Boolean = { false },
        live: Boolean = false,
        part: String? = null,
    ) = tv.show {
        CathodeTheme {
            val inset = rememberBarInset({ duration() }, live)
            BarBetweenTimes(inset, position, duration(), handle(), live, Modifier.width(Size.player).testTag("row"), part) {
                SeekBar({ position().toFloat() / duration() }, { 0f }, EDGES, emptyList(), handle(), Modifier.testTag("bar"))
            }
        }
    }

    /** Where [colour] is, from [left] to [right] along the bar. */
    private fun piece(left: Float, right: Float, colour: (Color) -> Boolean) =
        tv.drawn(Rect(left, 0f, right, 56f), colour).run { this.left to this.right }

    private fun assertPiece(expected: Pair<Float, Float>, actual: Pair<Float, Float>) {
        assertEquals(expected.first, actual.first, 2f)
        assertEquals(expected.second, actual.second, 2f)
    }

    private fun assertNothing(left: Float, right: Float) {
        assertFailsWith<IllegalStateException> { tv.drawn(Rect(left, 0f, right, 56f)) { it != Color.Black } }
    }

    @Test
    fun `waves and tracks stand where the drawing has them`() {
        show({ POSITION.toFloat() / DURATION })

        assertEquals(Rect(0f, 0f, 1728f, 56f), tv.bounds("bar"))
        assertPiece(0f to 281f, piece(0f, 285f, wave))
        assertPiece(289f to 632f, piece(285f, 636f, wave))
        assertPiece(640f to 827f, piece(636f, 831f, track))
        assertPiece(835f to 1244f, piece(831f, 1248f, track))
        assertPiece(1252f to 1728f, piece(1248f, 1728f, track))
        val ink = tv.drawn(tv.bounds("bar"), wave)
        assertEquals(14f, ink.top, 1f)
        assertEquals(42f, ink.bottom, 1f)
        val line = tv.drawn(Rect(700f, 0f, 760f, 56f), track)
        assertEquals(22f to 34f, line.top to line.bottom)
    }

    @Test
    fun `the handle stands clear of the wave and of the track`() {
        show({ POSITION.toFloat() / DURATION }, handle = true)

        val handle = tv.drawn(tv.bounds("bar")) { it == SysColor.inverseSurface }
        assertNear(Rect(632f, 0f, 640f, 56f), handle) // Its ends are round.
        assertPiece(289f to 624f, piece(285f, 631f, wave))
        assertPiece(648f to 827f, piece(641f, 831f, track))
    }

    @Test
    fun `with nothing to say, or at the start, it is one track`() {
        val position = mutableFloatStateOf(Float.NaN)
        show({ position.floatValue }, edges = emptyList())

        listOf(Float.NaN, -1f, 0f).forEach {
            position.floatValue = it
            assertPiece(0f to 1728f, piece(0f, 1728f, track))
            assertFailsWith<IllegalStateException>("$it") { piece(0f, 1728f, wave) }
        }
    }

    @Test
    fun `at the end it is one wave`() {
        show({ 1f }, edges = emptyList())

        assertPiece(0f to 1728f, piece(0f, 1728f, wave))
        assertFailsWith<IllegalStateException> { piece(0f, 1728f, track) }
    }

    @Test
    fun `chapters nearer than the gap draw nothing between them`() {
        show({ 0f }, edges = listOf(0f, 0.5f, 0.501f, 0.502f, 1f, 1.4f))

        assertPiece(0f to 860f, piece(0f, 866f, track))
        assertNothing(861f, 867f)
        assertPiece(868f to 1728f, piece(864f, 1728f, track))
    }

    @Test
    fun `what is loaded is lighter, from where you are and across a chapter`() {
        show({ 754f / 1810 }, loaded = { 910f / 1810 })

        assertPiece(724f to 827f, piece(720f, 831f, lighter))
        assertPiece(835f to 869f, piece(831f, 1248f, lighter))
        assertPiece(869f to 1244f, piece(869f, 1248f, track)) // Its end is round: the track shows beside it before.
        assertFailsWith<IllegalStateException> { piece(0f, 720f, lighter) }
    }

    @Test
    fun `nothing is loaded behind you, or when nobody knows`() {
        val loaded = mutableFloatStateOf(0.2f)
        show({ 0.5f }, edges = emptyList(), loaded = { loaded.floatValue })

        listOf(0.2f, 0.5f, 0.502f, Float.NaN, -1f).forEach {
            loaded.floatValue = it
            assertFailsWith<IllegalStateException>("$it") { piece(0f, 1728f, lighter) }
        }
        loaded.floatValue = 7f
        assertPiece(868f to 1728f, piece(0f, 1728f, lighter))
    }

    /** The drawing "Player — marked parts". */
    @Test
    fun `marked parts take their colour, watched or not`() {
        show({ 754f / 1810 }, loaded = { 910f / 1810 }, marks = MARKS)

        assertPiece(0f to 24f, piece(0f, 285f, blue))
        assertPiece(611f to 678f, piece(285f, 720f, yellow))
        assertPiece(1060f to 1098f, piece(720f, 1130f, yellow))
        assertPiece(1165f to 1184f, piece(1130f, 1248f, yellow))
        assertPiece(1642f to 1728f, piece(1248f, 1728f, blue))
        // On the wave it swings, on the track it is as thick as the track, and nothing shows under it.
        assertEquals(28f, tv.drawn(Rect(611f, 0f, 678f, 56f), yellow).height, 3f)
        assertEquals(12f, tv.drawn(Rect(1060f, 0f, 1098f, 56f), yellow).height)
        assertFailsWith<IllegalStateException> { piece(614f, 675f, wave) }
        assertFailsWith<IllegalStateException> { piece(1062f, 1096f, track) }
        assertPiece(24f to 281f, piece(0f, 285f, wave))
    }

    /** The drawing "Player — seeking into a marked part". */
    @Test
    fun `a part goes on on the other side of the handle`() {
        show({ POSITION.toFloat() / DURATION }, handle = true, marks = MARKS)

        assertPiece(611f to 624f, piece(285f, 632f, yellow))
        assertPiece(648f to 678f, piece(640f, 831f, yellow))
        assertNothing(625f, 631f)
        assertNothing(641f, 647f)
    }

    @Test
    fun `each kind has the colour of what it is to you`() {
        val kinds = SegmentKind.entries
        show({ 0f }, edges = emptyList(), marks = kinds.mapIndexed { index, kind -> Mark(index / 7f, (index + 1) / 7f, kind) })

        fun colour(kind: SegmentKind): Color {
            val middle = 1728f * (kinds.indexOf(kind) + 0.5f) / 7
            return listOf(CathodeColor.markPromotion, CathodeColor.markBookend, CathodeColor.markNotMusic)
                .first { runCatching { tv.drawn(Rect(middle, 26f, middle + 1, 30f), it::equals) }.isSuccess }
        }
        listOf(SegmentKind.Sponsor, SegmentKind.SelfPromotion, SegmentKind.Reminder)
            .forEach { assertEquals(CathodeColor.markPromotion, colour(it), "$it") }
        listOf(SegmentKind.Intro, SegmentKind.Outro, SegmentKind.Recap)
            .forEach { assertEquals(CathodeColor.markBookend, colour(it), "$it") }
        assertEquals(CathodeColor.markNotMusic, colour(SegmentKind.NotMusic))
    }

    @Test
    fun `a part can always be seen, and never leaves the bar`() {
        show(
            { 0f }, edges = emptyList(),
            marks = listOf(
                Mark(0.5f, 0.5001f, SegmentKind.Sponsor),
                Mark(0.9999f, 4f, SegmentKind.Sponsor),
                Mark(0.3f, 0.2f, SegmentKind.Sponsor),
                Mark(Float.NaN, 0.25f, SegmentKind.Sponsor),
                Mark(0.25f, Float.NaN, SegmentKind.Sponsor),
                Mark(1.2f, 1.4f, SegmentKind.Sponsor),
            ),
        )

        assertPiece(858f to 870f, piece(0f, 1700f, yellow))
        assertPiece(1716f to 1728f, piece(1000f, 1728f, yellow))
    }

    @Test
    fun `where two parts overlap, the one that began last shows`() {
        show(
            { 0f }, edges = emptyList(),
            marks = listOf(Mark(0.25f, 0.375f, SegmentKind.Intro), Mark(0.125f, 0.5f, SegmentKind.Sponsor)),
        )

        assertPiece(432f to 648f, piece(0f, 1728f, blue))
        assertPiece(216f to 432f, piece(0f, 440f, yellow))
        assertPiece(648f to 864f, piece(440f, 1728f, yellow))
    }

    @Test
    fun `its handle stays inside it`() {
        val position = mutableFloatStateOf(0f)
        show({ position.floatValue }, edges = emptyList(), handle = true)
        fun handle() = tv.drawn(tv.bounds("bar")) { it == SysColor.inverseSurface }

        assertEquals(0f, handle().left)
        position.floatValue = 1f
        assertEquals(1728f, handle().right)
    }

    @Test
    fun `moving composes nothing`() {
        val position = mutableFloatStateOf(0.1f)
        var composed = 0
        tv.show {
            CathodeTheme {
                composed++
                SeekBar({ position.floatValue }, { position.floatValue + 0.1f }, EDGES, MARKS, handle = true, Modifier.width(Size.player))
            }
        }
        tv.compose.waitForIdle()
        val before = composed

        repeat(10) { position.floatValue += 0.05f; tv.compose.waitForIdle() }

        assertEquals(before, composed)
    }

    @Test
    fun `under a bar the times stand at its ends`() {
        showTimes({ POSITION })

        assertEquals(48f, tv.bounds("times").height)
        assertEquals(4f to 44f, tv.bounds("position").run { top to bottom })
        assertEquals(0f, tv.bounds("position").left)
        assertEquals(1728f, tv.bounds("length").right, 1f)
        tv.compose.onNodeWithText("11:06").assertExists()
        tv.compose.onNodeWithText("30:10").assertExists()
    }

    @Test
    fun `under a bar a stream says LIVE and not how long it is`() {
        showTimes({ DURATION }, live = true)

        tv.compose.onNodeWithText("LIVE").assertExists()
        assertEquals(1728f, tv.bounds("length").right, 1f)
        tv.compose.onAllNodesWithText("30:10").assertCountEquals(1) // Where it is, on the left.
    }

    @Test
    fun `a length not known yet is not shown`() {
        showTimes({ 0 }, duration = 0)

        tv.compose.onAllNodesWithText("0:00").assertCountEquals(1)
    }

    /** The drawings "Player — controls" and "Player — live controls", whose bars go from 253 and 235 with a margin of 96. */
    @Test
    fun `between its times the bar has their middle, and as much room at both ends as the longest needs`() {
        val duration = mutableLongStateOf(DURATION)
        showBetween({ POSITION }, { duration.longValue })

        assertEquals(56f, tv.bounds("row").height)
        assertNear(Rect(113f, 0f, 1615f, 56f), tv.bounds("bar"), px = 2f)
        assertEquals(0f to 8f, tv.bounds("position").run { left to top })
        assertEquals(1728f to 8f, tv.bounds("length").run { right to top })

        duration.longValue = 600 * MINUTE
        assertNear(Rect(157f, 0f, 1571f, 56f), tv.bounds("bar"), px = 2f)
    }

    @Test
    fun `it stands still as the times go by, and with the handle`() {
        val position = mutableLongStateOf(0)
        val handle = mutableStateOf(false)
        showBetween({ position.longValue }, { DURATION }, handle = { handle.value })
        val bar = tv.bounds("bar")

        for (ms in listOf(7_000L, 11 * MINUTE + 11_000, 20 * MINUTE + 48_000, DURATION)) {
            position.longValue = ms
            assertEquals(bar, tv.bounds("bar"), formatTime(ms))
            assertTrue(tv.bounds("position").right <= bar.left - 32f, formatTime(ms))
        }
        handle.value = true
        assertEquals(bar, tv.bounds("bar"))
    }

    @Test
    fun `LIVE has its room too, however short the stream is`() {
        val duration = mutableLongStateOf(9 * MINUTE)
        showBetween({ duration.longValue }, { duration.longValue }, live = true)

        assertEquals(1728f, tv.bounds("length").right, 1f)
        assertEquals(32f, tv.bounds("length").left - tv.bounds("bar").right, 1f)

        duration.longValue = 20_467_000
        assertNear(Rect(139f, 0f, 1589f, 56f), tv.bounds("bar"), px = 2f)
    }

    /** The drawing "Player — seeking". */
    @Test
    fun `with the handle the time is a white pill under it, which stays on the row`() {
        val position = mutableLongStateOf(POSITION)
        showBetween({ position.longValue }, { DURATION }, handle = { true })
        fun pill() = tv.bounds("position")

        assertEquals(60f to 108f, pill().run { top to bottom })
        assertEquals(113f + 1502 * 666f / 1810, pill().center.x, 2f)
        assertEquals(100f, pill().width, 4f)
        val white = tv.drawn(pill()) { it == SysColor.inverseSurface }
        assertEquals(pill().width, white.width, 2f)
        tv.compose.onNodeWithText("30:10").assertExists()

        position.longValue = 0
        assertEquals(113f + 4, pill().center.x, 2f)
        position.longValue = DURATION
        assertEquals(1615f - 4, pill().center.x, 2f)
    }

    @Test
    fun `the pill names the marked part, whole at both ends`() {
        val position = mutableLongStateOf(POSITION)
        showBetween({ position.longValue }, { DURATION }, handle = { true }, part = "Self-promotion in a long language")

        tv.compose.onNodeWithText("11:06 · Self-promotion in a long language").assertExists()
        position.longValue = 0
        assertEquals(0f, tv.bounds("position").left)
        position.longValue = DURATION
        assertEquals(1728f, tv.bounds("position").right)
    }

    @Test
    fun `times are said as short as they can be`() {
        val said = listOf(-5L to "0:00", 7_999L to "0:07", POSITION to "11:06", 13_338_000L to "3:42:18", 36_000_000L to "10:00:00")

        said.forEach { (ms, text) -> assertEquals(text, formatTime(ms)) }
    }

    private val wave = { colour: Color -> colour == SysColor.primary }
    private val track = { colour: Color -> colour.red in 0.3f..0.4f && colour.red == colour.green }
    private val lighter = { colour: Color -> colour.red in 0.6f..0.68f && colour.red == colour.green }
    private val yellow = { colour: Color -> colour == CathodeColor.markPromotion }
    private val blue = { colour: Color -> colour == CathodeColor.markBookend }
}
