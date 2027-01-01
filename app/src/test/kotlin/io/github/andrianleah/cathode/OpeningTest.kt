package io.github.andrianleah.cathode

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.FullyDrawnReporter
import androidx.activity.FullyDrawnReporterOwner
import androidx.activity.compose.LocalFullyDrawnReporterOwner
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.cathode.core.designsystem.token.Motion
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The page under the opening, in a colour that none of its light has. */
private val PAGE = Color(0xFF004000)

/** Longer than the opening waits for frames that come in time, which a test's all do. */
private const val CALM_MS = 240L

@RunWith(RobolectricTestRunner::class)
class OpeningTest {
    @get:Rule val tv = TvRule()

    private val clock get() = tv.compose.mainClock

    private fun window(): PixelMap = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888).also {
        val picture = checkNotNull(ApplicationProvider.getApplicationContext<Context>().getDrawable(R.drawable.opening_window))
        picture.setBounds(0, 0, 1920, 1080)
        picture.draw(Canvas(it))
    }.asImageBitmap().toPixelMap()

    private fun PixelMap.levels(x: Int, y: Int) = this[x, y].let { listOf(it.red, it.green, it.blue).map { level -> level * 255 } }

    /** What a test changes is known to what is shown, before the clock moves on. */
    private fun change(what: () -> Unit) {
        what()
        tv.compose.waitForIdle()
    }

    private fun assertOpeningStands() = tv.compose.onNodeWithTag("opening").assertExists()

    private fun assertOpeningGone() {
        tv.compose.onNodeWithTag("opening").assertDoesNotExist()
        val screen = tv.screen()
        for (y in 8 until 1080 step 67) for (x in 8 until 1920 step 67) assertEquals(PAGE, screen[x, y], "at $x, $y")
    }

    /** Android's window, then the app's lights added up: a difference would show as a flicker at every start. */
    @Test
    fun `the app goes on from the window Android shows, unseen`() {
        tv.show { Opening(leaving = false) }
        val app = tv.screen()
        val android = window()
        var most = 0f
        var sum = 0f
        var count = 0
        for (y in 8 until 1080 step 24) for (x in 8 until 1920 step 24) {
            app.levels(x, y).zip(android.levels(x, y)).forEach { (ours, theirs) ->
                most = maxOf(most, abs(ours - theirs))
                sum += abs(ours - theirs)
                count++
            }
        }
        assertTrue(sum / count < 2f, "on average ${sum / count} levels apart")
        assertTrue(most <= 24f, "at most $most levels apart")
        val (play, beam, name) = listOf(app[468, 540], app[400, 150], app[874, 540])
        assertTrue(play.red > 0.95f && play.green > 0.9f && play.blue > 0.75f, "the play is ivory: $play")
        assertTrue(beam.red > 0.6f && beam.blue < 0.4f, "a beam of red light comes down to it: $beam")
        assertTrue(name.red > 0.95f && name.green > 0.95f && name.blue > 0.95f, "the name stands beside it: $name")
        assertEquals(Color.Black, app[1700, 300], "the rest is dark")
    }

    /** For a look at it at the screen's own size, edges and all: `app/build/pictures/opening.png`. */
    @Test
    fun `its picture`() {
        tv.show { Opening(leaving = false) }
        tv.savePicture("opening")
    }

    @Test
    fun `it stands for as long as the page below is not there`() {
        clock.autoAdvance = false
        tv.show {
            Box(Modifier.fillMaxSize().background(PAGE))
            Opening(leaving = false)
        }
        clock.advanceTimeBy(10_000)
        assertOpeningStands()
        assertTrue(tv.screen()[468, 540].green > 0.9f, "the play is still there")
    }

    /** All that is outside the play is dark, and turns away with the beams: the page shows where the play was first. */
    @Test
    fun `the play opens onto the page below, and then nothing is left of the opening`() {
        clock.autoAdvance = false
        var leaving by mutableStateOf(false)
        tv.show {
            Box(Modifier.fillMaxSize().background(PAGE))
            Opening(leaving)
        }
        clock.advanceTimeByFrame()
        change { leaving = true }
        clock.advanceTimeBy(CALM_MS + Motion.openingBeams * 35 / 100)
        val partly = tv.screen()
        val play = partly[468, 540]
        assertTrue(play.green >= PAGE.green - 0.01f && play.blue < 0.5f, "the page shows where the play was: $play")
        assertTrue(partly[1700, 300].green < 0.02f, "far from the play it is dark but for the light: ${partly[1700, 300]}")
        val light = (8 until 1920 step 24).sumOf { x -> partly[x, 700].red.toDouble() }
        assertTrue(light > 5, "there is still light: $light")

        clock.advanceTimeBy(Motion.openingBeams.toLong())
        assertOpeningGone()
    }

    @Test
    fun `a late frame slows the opening down, it does not make it jump`() {
        assertEquals(16f / Motion.openingBeams, openingAfter(done = 0f, frameMs = 16f), 0.0001f)
        assertEquals(openingAfter(0.25f, frameMs = LATE_FRAME_MS), openingAfter(0.25f, frameMs = 400f), "400 ms late")
        assertTrue(openingAfter(0.25f, frameMs = 400f) < 0.35f)
        assertEquals(1f, openingAfter(0.99f, frameMs = 50f), "and it ends at its end")
    }

    @Test
    fun `it begins to move once a few frames in a row have come in time, or after two seconds at most`() {
        val frames = InTime()
        repeat(CALM_FRAMES - 1) { assertTrue(!frames.calmAfter(16f)) }
        assertTrue(!frames.calmAfter(80f), "a late one: the count begins again")
        repeat(CALM_FRAMES - 1) { assertTrue(!frames.calmAfter(16f)) }
        assertTrue(frames.calmAfter(16f))

        val drawnLate = InTime()
        repeat(CALM_FRAMES - 1) { assertTrue(!drawnLate.calmAfter(16f)) }
        assertTrue(!drawnLate.calmAfter(16f, late = true), "it came in time, but one before it was drawn late")

        val never = InTime()
        repeat(39) { assertTrue(!never.calmAfter(50f)) }
        assertTrue(never.calmAfter(50f), "two seconds of late frames: it waits no longer")
    }

    @Test
    fun `the light only goes out, and the play and the name are gone before the beams have parted`() {
        assertEquals(OpeningFrame(swing = 0f, light = 1f, mark = 1f, dark = 1f), openingFrame(0f))
        assertEquals(OpeningFrame(swing = 1f, light = 0f, mark = 0f, dark = 0f), openingFrame(1f))
        assertEquals(0f, openingFrame(0.34f).mark)
        assertEquals(1f, openingFrame(0.6f).dark, "the dark is whole until the beams are well apart")
        var before = openingFrame(0f)
        for (step in 1..100) {
            val now = openingFrame(step / 100f)
            assertTrue(now.swing >= before.swing && now.light <= before.light && now.mark <= before.mark && now.dark <= before.dark)
            before = now
        }
    }

    // What says that the first page shows, and when the opening leaves for it.

    private val reporter = FullyDrawnReporter({ it.run() }) {}
    private var keys = 0
    private var left = 0

    private fun showUnderOpening(page: @Composable () -> Unit) {
        clock.autoAdvance = false
        val owner = object : FullyDrawnReporterOwner {
            override val fullyDrawnReporter = reporter
        }
        tv.show {
            CompositionLocalProvider(LocalFullyDrawnReporterOwner provides owner) {
                UnderOpening(opens = true, onLeaving = { left++ }) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    Box(Modifier.fillMaxSize().background(PAGE).focusRequester(focus).onKeyEvent { keys++ > -1 }.focusable()) { page() }
                }
            }
        }
        clock.advanceTimeByFrame()
    }

    @Test
    fun `it leaves once the first page says that it has what it shows`() {
        var loaded by mutableStateOf(false)
        showUnderOpening { ReportDrawnWhen { loaded } }
        clock.advanceTimeBy(1_500)
        assertOpeningStands()
        assertEquals(0, left)

        change { loaded = true }
        clock.advanceTimeBy(CALM_MS + Motion.openingBeams + 100)
        assertOpeningGone()
        assertEquals(1, left, "and whoever waits for it to leave has heard so, once")
    }

    @Test
    fun `a page that never says so is not waited for long`() {
        showUnderOpening {}
        clock.advanceTimeBy(PAGE_WAIT_MS - 200)
        assertOpeningStands()

        clock.advanceTimeBy(200 + CALM_MS + Motion.openingBeams + 100)
        assertOpeningGone()
    }

    /** The page has the focus all along, so the key does what it does: whoever pressed it sees that at once. */
    @Test
    fun `a key is not lost, and the opening leaves for it`() {
        showUnderOpening { ReportDrawnWhen { false } }
        change { tv.press(Key.DirectionDown) }
        assertEquals(2, keys, "down and up reached the page")

        clock.advanceTimeBy(CALM_MS + Motion.openingBeams + 100)
        assertOpeningGone()
    }

    /** Android's window has the opening's picture: where it showed, the opening goes on from it. */
    @Test
    fun `it comes whenever Android has shown its window first`() {
        val opened = Intent(Intent.ACTION_MAIN)
        assertTrue(opened.showsOpening(restored = false, first = true), "opened")
        assertTrue(opened.showsOpening(restored = false, first = false), "opened again after Back, in the same run")
        assertTrue(opened.showsOpening(restored = true, first = true), "made again in a new process: Android had ended Cathode behind another app")
        assertTrue(!opened.showsOpening(restored = true, first = false), "made again in the same run, as with the size of the screen")
        assertTrue(!Intent().putExtra(MainActivity.EXTRA_VIDEO_ID, "aaaaaaaaaaa").showsOpening(restored = false, first = true), "a video")
        assertTrue(!Intent().putExtra(MainActivity.EXTRA_SMOKE, true).showsOpening(restored = false, first = true), "the smoke run")
    }

    @Test
    fun `without an opening the pages are there alone`() {
        tv.show { UnderOpening(opens = false, onLeaving = {}) { Box(Modifier.fillMaxSize().background(PAGE)) } }
        assertOpeningGone()
    }
}
