package io.github.andrianleah.cathode.core.feed

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Space
import org.junit.Test
import kotlin.test.assertEquals

/** In px of the drawings, 1920 wide at density 2. */
class RowsGeometryTest {
    private val drawings = Density(2f)

    private fun rowScrolls(count: Int, focused: IntRange, start: Dp = Space.pageStart) =
        with(drawings) { focused.map { rowScroll(it, count, videoSizes(start)) } }

    @Test
    fun `from the third card on a row brings the focus to the second place`() {
        assertEquals(listOf(0f, 0f, 536f, 1072f, 1608f), rowScrolls(count = 15, 0..4))
    }

    @Test
    fun `a row stops where its last card, with the focus, ends at the page's margin`() {
        assertEquals(listOf(0f, 0f, 536f, 1072f, 1080f), rowScrolls(count = 5, 0..4))
        assertEquals(listOf(0f, 0f), rowScrolls(count = 2, 0..1))
        assertEquals(listOf(0f), rowScrolls(count = 1, 0..0))
    }

    @Test
    fun `a row that starts nearer to the edge has room for more, and ends at the same margin`() {
        assertEquals(listOf(0f, 0f, 536f, 1000f, 1000f), rowScrolls(5, 0..4, Space.playerSide))
    }

    @Test
    fun `a row is as tall as its largest card, its title and the way to the next`() {
        with(drawings) {
            assertEquals(689f, rowHeight(hasWave = true))
            assertEquals(661f, rowHeight(hasWave = false))
        }
    }

    @Test
    fun `without a title a row is as much lower, and as far from the next`() {
        with(drawings) { assertEquals(661f - 104f, rowHeight(hasWave = false, hasTitle = false)) }
    }

    @Test
    fun `the row with the focus stands at the top of the page`() {
        assertEquals(listOf(0f, 689f, 1350f), (0..2).map { pageScroll(it, listOf(689f, 661f, 661f)) })
    }

    @Test
    fun `between two places everything is in proportion, and past the ends nothing changes`() {
        val places = listOf(0f, 100f, 300f)
        assertEquals(200f, between(1.5f, count = 3) { places[it] })
        assertEquals(300f, between(2.2f, count = 3) { places[it] })
        assertEquals(0f, between(-0.1f, count = 3) { places[it] })
    }
}
