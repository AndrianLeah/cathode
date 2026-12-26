package io.github.andrianleah.cathode.feature.player

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.cathode.core.model.Chapter
import io.github.andrianleah.cathode.core.model.Preview
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isAbout
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test

class SeekingTest : PlayerScreenTest() {
    private val marked = player.state.value.copy(segments = PlayerSamples.segments)

    private fun at(ms: Long) = tv.compose.runOnIdle { player.progress.value = player.progress.value.copy(positionMs = ms) }

    private fun assertAim(text: String) = tv.compose.onNodeWithText(text, useUnmergedTree = true).assertExists()

    private fun picture(chapter: Int) = tv.bounds("picture", inside = "chapter $chapter")

    // What the keys do

    @Test
    fun `from the video, Right aims, the video jumps, and the view goes`() {
        show()
        at(60_000)
        tv.press(Key.DirectionRight)
        assertAim("1:10")
        assertCalls()

        later(1_000)

        assertCalls("seekTo 70000")
        assertVideo()
    }

    @Test
    fun `from the controls the view stays, and goes like them`() {
        show()
        at(60_000)
        pressOk()
        tv.press(Key.DirectionUp)
        assertSeeking()
        assertAim("1:00")
        tv.press(Key.DirectionLeft)
        assertAim("0:50")
        later(1_000)
        assertCalls("seekTo 50000")
        assertSeeking()

        later(3_000)

        assertVideo()
    }

    @Test
    fun `OK goes there at once, and back to where you were`() {
        show()
        at(60_000)
        tv.press(Key.DirectionRight, times = 2)
        pressOk()
        assertCalls("seekTo 80000")
        assertVideo()

        pressOk()
        tv.press(Key.DirectionUp)
        tv.press(Key.DirectionRight)
        pressOk()
        assertCalls("seekTo 70000")
        assertControls()
    }

    @Test
    fun `Back goes nowhere, Down goes there and shows the controls`() {
        show()
        at(60_000)
        tv.press(Key.DirectionRight)
        tv.back()
        later(1_000)
        assertCalls()
        assertVideo()

        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionDown)
        assertControls()
        assertCalls("seekTo 70000")
    }

    @Test
    fun `held, it goes on by itself and the video jumps once`() {
        show()
        at(0)
        tv.hold(Key.DirectionRight, ms = 3_000)
        later(1_000)

        val aimed = calls().single().removePrefix("seekTo ").toLong()
        assertTrue(aimed > 300_000, "$aimed")
        assertVideo()
    }

    @Test
    fun `the remote's own keys seek from the controls too`() {
        show()
        at(60_000)
        pressOk()
        tv.press(Key.MediaFastForward)
        assertAim("1:10")
        tv.press(Key.MediaRewind, times = 2)
        assertAim("0:50")
        tv.back()
        assertControls()
    }

    @Test
    fun `before the length is known nothing happens`() {
        show()
        tv.compose.runOnIdle { player.progress.value = Progress() }

        tv.press(Key.DirectionRight)

        assertVideo()
    }

    @Test
    fun `the video changes while you aim, and the view goes`() {
        show()
        tv.press(Key.DirectionRight)

        change { it.copy(video = PlayerSamples.upNext.cards[0], chapters = emptyList()) }
        later(1_000)

        assertVideo()
        assertCalls()
        assertHasFocus()
    }

    // Along the chapters

    @Test
    fun `the chapters stand where drawing 14 has them`() {
        show()
        at(656_000)
        tv.press(Key.DirectionRight)

        assertNear(Rect(96f, 529f, 476f, 743f), picture(0))
        assertNear(Rect(516f, 529f, 976f, 788f), picture(1))
        assertNear(Rect(1016f, 529f, 1396f, 743f), picture(2))
        assertNear(Rect(1436f, 529f, 1816f, 743f), picture(3))
        assertNear(Rect(209f, 924f, 1711f, 980f), tv.bounds("bar"), px = 2f)
        assertEquals(1008f, tv.bounds("position").center.y)
    }

    @Test
    fun `the chapter you come into grows, and the row moves so that it stands second`() {
        val many = List(60) { Chapter("Chapter $it", it * 60_000L, null) }
        player.state.value = player.state.value.copy(chapters = many)
        player.progress.value = Progress(positionMs = 0, durationMs = 3_600_000)
        show()
        tv.press(Key.DirectionRight)
        assertEquals(96f, picture(0).left)
        assertEquals(460f, picture(0).width, 1f)

        at(600_000)
        tv.press(Key.DirectionLeft)
        tv.back()
        tv.press(Key.DirectionRight)

        assertNear(Rect(516f, 529f, 976f, 788f), picture(10))
        assertEquals(380f, picture(9).width, 1f)
        val composed = tv.compose.onAllNodes(SemanticsMatcher("a chapter") { node ->
            node.config.any { (key, value) -> key.name == "TestTag" && value.toString().startsWith("chapter ") }
        }, useUnmergedTree = true).fetchSemanticsNodes().size
        assertTrue(composed <= 9, "$composed")
    }

    @Test
    fun `the last chapter ends at the margin`() {
        val many = List(8) { Chapter("Chapter $it", it * 60_000L, null) }
        player.state.value = player.state.value.copy(chapters = many)
        player.progress.value = Progress(positionMs = 450_000, durationMs = 480_000)
        show()
        tv.press(Key.DirectionRight)

        assertEquals(1824f, picture(7).right, 1f)
    }

    // The marked parts

    @Test
    fun `aiming into a marked part the pill says its name`() {
        player.state.value = marked
        show()
        at(656_000)
        tv.press(Key.DirectionRight)
        assertAim("11:06 · Sponsor")

        tv.press(Key.DirectionRight, times = 5)
        assertAim("11:56")
    }

    @Test
    fun `where two parts meet or overlap, it is the one that began last`() {
        val parts = listOf(
            Segment(SegmentKind.Intro, 0, 70_000),
            Segment(SegmentKind.Sponsor, 70_000, 200_000),
            Segment(SegmentKind.SelfPromotion, 90_000, 100_000),
        )
        player.state.value = player.state.value.copy(segments = parts)
        show()
        at(50_000)
        tv.press(Key.DirectionRight)
        assertAim("1:00 · Intro")
        tv.press(Key.DirectionRight)
        assertAim("1:10 · Sponsor")
        tv.press(Key.DirectionRight, times = 2)
        assertAim("1:30 · Self-promotion")
        tv.press(Key.DirectionRight)
        assertAim("1:40 · Sponsor")
    }

    // Without chapters

    /** A sheet of 3 × 2 pictures, each of one colour. */
    private fun sheet(name: String, colors: List<Color>): String {
        val bitmap = Bitmap.createBitmap(96, 36, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        colors.forEachIndexed { index, color ->
            val x = index % 3 * 32f
            val y = index / 3 * 18f
            canvas.drawRect(x, y, x + 32, y + 18, Paint().apply { this.color = color.toArgb() })
        }
        val file = File.createTempFile(name, ".png").apply { deleteOnExit() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.toURI().toString()
    }

    private val colors = listOf(Color.Red, Color.Green, Color.Blue, Color.Cyan, Color.Magenta, Color.Yellow)

    private fun showWithoutChapters() {
        player.state.value = player.state.value.copy(chapters = emptyList())
        show { }
    }

    @Test
    fun `without chapters the moment's own picture stands over the handle`() {
        val sheet = sheet("first", colors)
        player.previews = { Preview(sheet, column = 1, row = 1, columns = 3, rows = 2) }
        showWithoutChapters()
        at(656_000)
        tv.press(Key.DirectionRight)

        assertNear(Rect(602f, 704f, 922f, 884f), tv.bounds("preview"), px = 3f)
        // Up to its very edge: nothing of the pictures beside it on the sheet.
        assertNear(tv.bounds("preview"), tv.drawn(tv.bounds("preview")) { it.isAbout(Color.Magenta) }, px = 1f)
    }

    @Test
    fun `it never leaves the bar's ends`() {
        val sheet = sheet("ends", colors)
        player.previews = { Preview(sheet, column = 0, row = 0, columns = 3, rows = 2) }
        showWithoutChapters()
        at(10_000)
        tv.press(Key.DirectionLeft)
        assertEquals(tv.bounds("bar").left, tv.bounds("preview").left, 1f)
        tv.back()
        at(1_800_000)
        tv.press(Key.DirectionRight)

        assertEquals(tv.bounds("bar").right, tv.bounds("preview").right, 1f)
    }

    @Test
    fun `the last picture stays until the next one is there`() {
        val sheet = sheet("stays", colors)
        player.previews = { ms -> if (ms < 80_000) Preview(sheet, 0, 0, 3, 2) else Preview("file:///nowhere.png", 0, 0, 3, 2) }
        showWithoutChapters()
        at(60_000)
        tv.press(Key.DirectionRight)
        tv.drawn(tv.bounds("preview")) { it.isAbout(Color.Red) }

        tv.press(Key.DirectionRight)

        assertAim("1:20")
        tv.drawn(tv.bounds("preview")) { it.isAbout(Color.Red) }
    }

    @Test
    fun `a video without pictures shows none`() {
        showWithoutChapters()
        tv.press(Key.DirectionRight)

        assertSeeking()
        assertGone("preview")
        tv.compose.onNodeWithTag("bar").assertExists()
        tv.compose.onNode(hasTestTag("chapter 0")).assertDoesNotExist()
    }

    // Beside the drawings

    @Test
    fun `seeking into a marked part is its drawing`() {
        player.state.value = marked
        showPicture("aurora-lake")
        at(656_000)
        tv.press(Key.DirectionRight)
        tv.savePicture("seeking-marked")
    }

    @Test
    fun `seeking without chapters is its drawing`() {
        player.previews = { Preview(PlayerSamples.chapters[1].pictureUrl!!, 0, 0, 1, 1) }
        player.state.value = player.state.value.copy(chapters = emptyList())
        showPicture("aurora-lake")
        at(656_000)
        tv.press(Key.DirectionRight)
        tv.savePicture("seeking-without-chapters")
    }
}
