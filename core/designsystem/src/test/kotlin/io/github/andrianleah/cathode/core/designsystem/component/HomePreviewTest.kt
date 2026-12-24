package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

/** The small Home of drawing 28, and the one with larger cards beside it, where they have it, in px. */
@RunWith(RobolectricTestRunner::class)
class HomePreviewTest {
    @get:Rule val tv = TvRule()

    private var cards by mutableIntStateOf(4)

    private fun show() = tv.show {
        CathodeTheme { HomePreview(cards, Modifier.offset(568.dp, 76.dp).testTag("home")) }
    }

    private val place = Rect(1136f, 152f, 1856f, 557f)

    private fun at(x: Float, y: Float) = tv.colorAt(place.topLeft + Offset(x, y))

    /** What is drawn of [color] in a part of the small screen, in px of it. */
    private fun drawn(color: Color, within: Rect) = tv.drawn(within.translate(place.topLeft)) { it == color }.translate(-place.topLeft)

    /** The cards of a row, from the left edge of one to the next one's, half way down them. */
    private fun edges(y: Float): List<Int> {
        val screen = tv.screen()
        fun lit(x: Int) = screen[(place.left + x).toInt(), (place.top + y).toInt()] != Color.Black
        return (40 until 714).filter { lit(it) && !lit(it - 1) || !lit(it) && lit(it - 1) }
    }

    private fun assertEdges(expected: List<Int>, y: Float) {
        val found = edges(y)
        assertEquals(expected.size, found.size, "$found")
        expected.zip(found).forEach { (there, here) -> assertEquals(there.toFloat(), here.toFloat(), 1f, "$found") }
    }

    @Test
    fun `four cards in a row, and one more cut by the edge`() {
        show()
        tv.savePicture("small-home-4")

        assertEquals(place, tv.bounds("home"))
        assertNear(Rect(66f, 58f, 219.4f, 144.4f), drawn(SysColor.inverseSurface, Rect(20f, 20f, 700f, 390f)))
        assertEdges(listOf(66, 219, 234, 376, 391, 533, 548, 690, 705), y = 100f)
        assertEdges(listOf(66, 208, 223, 365, 380, 522, 537, 679, 694), y = 274f)
        assertNear(Rect(234f, 58f, 376f, 138f), drawn(SysColor.surfaceContainerHigh, Rect(225f, 50f, 385f, 145f)))
        assertNear(Rect(66f, 234f, 208f, 314f), drawn(SysColor.surfaceContainerHigh, Rect(60f, 225f, 215f, 320f)))
    }

    @Test
    fun `or three larger ones`() {
        cards = 3
        show()
        tv.savePicture("small-home-3")

        assertNear(Rect(66f, 58f, 266.9f, 171.4f), drawn(SysColor.inverseSurface, Rect(20f, 20f, 700f, 390f)))
        assertEdges(listOf(66, 267, 282, 468, 483, 669, 684), y = 100f)
        assertEdges(listOf(66, 252, 267, 453, 468, 654, 669), y = 320f)
        assertNear(Rect(66f, 274f, 252f, 379f), drawn(SysColor.surfaceContainerHigh, Rect(60f, 265f, 260f, 385f)))
    }

    @Test
    fun `around them the rail, on Home, and the rows' titles and words`() {
        show()

        assertNear(Rect(26f, 126f, 42f, 142f), drawn(SysColor.primaryContainer, Rect(0f, 0f, 720f, 405f)))
        listOf(84f, 168f, 210f, 252f, 294f).forEach {
            assertNear(Rect(26f, it, 42f, it + 16f), drawn(SysColor.surfaceContainerHigh, Rect(20f, it - 10f, 48f, it + 26f)))
        }
        assertNear(Rect(66f, 30f, 256f, 42f), drawn(SysColor.outline, Rect(20f, 20f, 700f, 50f)))
        assertNear(Rect(66f, 206f, 216f, 218f), drawn(SysColor.surfaceContainerHigh, Rect(60f, 200f, 500f, 225f)))
        assertNear(Rect(66f, 156.4f, 168.2f, 166.4f), drawn(SysColor.surfaceContainerHigh, Rect(60f, 146f, 230f, 180f)), 1.5f)
        assertNear(Rect(234f, 150f, 336.2f, 160f), drawn(SysColor.surfaceContainerHigh, Rect(230f, 145f, 380f, 180f)), 1.5f)
    }

    @Test
    fun `nothing of it is outside its round corners`() {
        listOf(4, 3).forEach { count ->
            cards = count
            if (count == 4) show() else tv.compose.waitForIdle()

            val screen = tv.screen()
            val outside = (0 until 1080 step 2).flatMap { y -> (1000 until 1920 step 2).map { x -> Offset(x + 0f, y + 0f) } }
                .filter { !place.contains(it) && screen[it.x.toInt(), it.y.toInt()] != Color.Black }
            assertEquals(emptyList(), outside)
            // Corners of 56 px are 16.4 px in from the square's own, and the edge is 4 px thick.
            listOf(12f to 12f, 708f to 12f, 12f to 393f, 708f to 393f).forEach { (x, y) -> assertEquals(Color.Black, at(x, y), "$count: $x, $y") }
            listOf(360f to 2f, 2f to 200f, 718f to 200f, 360f to 403f, 18.5f to 18.5f).forEach { (x, y) ->
                assertEquals(SysColor.outlineVariant, at(x, y), "$count: $x, $y")
            }
        }
    }
}
