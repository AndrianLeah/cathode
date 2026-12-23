package io.github.andrianleah.cathode.feature.search

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithText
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
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** What you search for, where drawings 5 to 7 have it, in their px. */
@RunWith(RobolectricTestRunner::class)
class QueryTest {
    @get:Rule val tv = TvRule()

    private var words by mutableStateOf("")
    private var caret by mutableStateOf(true)
    private val page = Rect(100f, 0f, 1920f, 200f)

    private fun show(words: String) {
        this.words = words
        tv.show { CathodeTheme { Query(this.words, caret, Modifier.padding(start = 88.dp, top = 24.dp, end = 48.dp).testTag("query")) } }
    }

    private fun draws(color: Color) = tv.drawn(page) { it == color }

    /** How tall an "l" of these words is drawn, which says their size. */
    private fun tall(words: String): Float {
        this.words = words
        tv.compose.waitForIdle()
        return draws(SysColor.onSurface).height
    }

    @Test
    fun `large, with the caret after it`() {
        show("cab")
        assertEquals(Rect(176f, 48f, 1824f, 176f), tv.bounds("query"))
        assertNear(Rect(395f, 64f, 403f, 160f), draws(SysColor.primary), 2f)
        assertNear(Rect(180f, 68f, 378f, 153f), draws(SysColor.onSurface), 3f)
        tv.compose.onNodeWithText("cab").assertExists()
    }

    @Test
    fun `with nothing typed, the caret and Search in grey after it`() {
        show("")
        assertNear(Rect(176f, 64f, 184f, 160f), draws(SysColor.primary))
        assertNear(Rect(205f, 68f, 591f, 154f), draws(SysColor.onSurfaceVariant), 4f)
        tv.compose.onNodeWithText("Search").assertExists()
    }

    @Test
    fun `a space typed last moves the caret`() {
        show("cab")
        val before = draws(SysColor.primary).left
        words = "cab "
        tv.compose.waitForIdle()
        assertTrue(draws(SysColor.primary).left > before + 20f)
    }

    @Test
    fun `longer words are smaller, in two steps, and then lose their start`() {
        show("")
        val large = tall("l".repeat(30))
        val medium = tall("l".repeat(60))
        val small = tall("l".repeat(75))
        assertEquals(45f / 57f, medium / large, 0.03f)
        assertEquals(36f / 57f, small / large, 0.03f)
        assertTrue(draws(SysColor.primary).right <= 1824f)

        assertEquals(small, tall("l".repeat(200)), 1f)
        assertNear(Rect(1816f, 64f, 1824f, 160f), draws(SysColor.primary))
        val shown = tv.drawn(page) { it != Color.Black }
        assertTrue(shown.left >= 176f)
        assertTrue(draws(SysColor.onSurface).left > shown.left + 40f, "It does not fade in")
    }

    @Test
    fun `without the caret the words stay where they are`() {
        show("cab")
        val before = draws(SysColor.onSurface)
        caret = false
        tv.compose.waitForIdle()
        assertEquals(before, draws(SysColor.onSurface))
        assertFailsWith<IllegalStateException> { draws(SysColor.primary) }
    }

    @Test
    fun `the caret does not blink`() {
        show("cab")
        repeat(4) {
            tv.compose.mainClock.advanceTimeBy(400)
            draws(SysColor.primary)
        }
    }
}
