package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isOneToRead
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rows of drawings 9, 10 and 24 where they have them, in their px. */
@RunWith(RobolectricTestRunner::class)
class ColumnRowTest {
    @get:Rule val tv = TvRule()

    private var chosen by mutableStateOf("All")
    private var last by mutableStateOf("Two Wheels North")
    private var picked = 0

    private fun show() = tv.show {
        CathodeTheme {
            Column(Modifier.offset(88.dp, 24.dp)) {
                val all = RowPicture.Symbol(R.drawable.symbol_subscriptions, R.drawable.symbol_subscriptions_filled)
                ColumnRow("All", all, new = false, chosen == "All", { picked++ }, Modifier.testTag("all"))
                ColumnRow("Field Notes", RowPicture.Person(null), new = true, chosen == "Field Notes", {}, Modifier.testTag("new"))
                ColumnRow(last, RowPicture.Person(null), new = false, chosen == last, {}, Modifier.testTag("last"))
            }
        }
    }

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    /** What a row draws of a colour, wherever it is. */
    private fun drawn(tag: String, color: Color) = tv.drawn(tv.bounds(tag).copy(right = 1000f)) { it == color }

    @Test
    fun `the chosen one is deep red with large corners, its icon filled`() {
        show()

        assertEquals(Rect(176f, 48f, 560f, 144f), tv.bounds("all"))
        assertNear(Rect(176f, 48f, 347f, 144f), drawn("all", SysColor.primaryContainer), 2f)
        assertEquals(SysColor.primaryContainer, tv.colorAt(Offset(188f, 60f)))
        assertEquals(Color.Black, tv.colorAt(Offset(179f, 51f)))
        assertEquals(Rect(200f, 72f, 248f, 120f), tv.bounds("icon"))
        assertEquals(SysColor.onPrimaryContainer, tv.colorAt(Offset(212f, 110f))) // Its lower part, which is filled.
        assertEquals(276f, tv.bounds("name", inside = "all").left)
        tv.compose.onNodeWithTag("all").assertIsSelected()
    }

    @Test
    fun `new videos make the picture a cookie, the name white and a dot at the end`() {
        show()

        assertNear(Rect(188f, 156f, 259f, 227f), drawn("new", avatarColor("Field Notes")), 2f)
        assertNear(Rect(544f, 184f, 560f, 200f), drawn("new", SysColor.primary))
        val name = tv.bounds("name", inside = "new")
        assertEquals(276f, name.left)
        tv.drawn(name) { it == SysColor.onSurface }
        tv.compose.onNodeWithTag("new").assertContentDescriptionEquals("Field Notes, new videos")
        assertTrue(tv.isOneToRead("new"))
    }

    @Test
    fun `at rest it is its picture and its name in grey, whole when there is room`() {
        show()

        assertNear(Rect(192f, 256f, 256f, 320f), drawn("last", avatarColor("Two Wheels North")))
        val words = drawn("last", SysColor.onSurfaceVariant)
        assertEquals(533f, words.right, 3f)
        assertTrue(runCatching { drawn("last", SysColor.primary) }.isFailure)
    }

    @Test
    fun `with the focus it is a white pill around the picture and the name`() {
        last = "Quiet Hours"
        show()
        focus("last")
        tv.savePicture("column")

        val pill = drawn("last", SysColor.inverseSurface)
        assertNear(Rect(176f, 240f, 488f, 336f), pill, 3f)
        assertEquals(Color.Black, tv.colorAt(Offset(188f, 252f)))
        assertNear(Rect(192f, 256f, 256f, 320f), drawn("last", avatarColor("Quiet Hours")))
        focus("all")
        tv.press(Key.DirectionCenter)
        assertEquals(1, picked)
    }

    @Test
    fun `the longest names stay in the column`() {
        last = "W".repeat(60)
        show()
        focus("last")
        assertTrue(drawn("last", SysColor.inverseSurface).right <= 560f)
        assertEquals(96f, tv.bounds("last").height)
        assertTrue(tv.bounds("name", inside = "last").right <= 544f)
    }
}
