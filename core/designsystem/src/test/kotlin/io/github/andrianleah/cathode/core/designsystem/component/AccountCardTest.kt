package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.testing.AccountSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.along
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.isOneToRead
import io.github.andrianleah.cathode.core.testing.get
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Drawing 27's accounts where it has them, in its px. */
@RunWith(RobolectricTestRunner::class)
class AccountCardTest {
    @get:Rule val tv = TvRule()

    private var second by mutableStateOf(AccountSamples.livingRoom)
    private var busy by mutableStateOf(false)
    private val chosen = mutableListOf<String>()
    private val slot = Rect(880f, 396f, 1120f, 636f)

    private fun show() = tv.show {
        CathodeTheme {
            Row(Modifier.offset(212.dp, 198.dp)) {
                Person(AccountSamples.maya, "maya", inUse = true, busy = false)
                Person(second, "second", inUse = false, busy)
                AddAccountCard("Add account", { chosen += "add" }, Modifier.testTag("add"))
            }
        }
    }

    @Composable
    private fun Person(account: Account, tag: String, inUse: Boolean, busy: Boolean) = AccountCard(
        account.name, account.address, account.pictureUrl, inUse, busy, { chosen += account.id }, Modifier.testTag(tag),
    )

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    private fun shape(within: Rect, name: String) = tv.drawn(within) { it == avatarColor(name) }

    /** Whether the shape in the slot is its own mirror image, as a cookie is that stands with a lobe on top. */
    private fun upright(): Boolean {
        val screen = tv.screen()
        fun shown(degrees: Int, reach: Float) = screen[slot.along(degrees.toFloat(), reach)] != Color.Black
        return (1..179 step 4).all { degrees -> (40..49).all { shown(degrees, it / 50f) == shown(-degrees, it / 50f) } }
    }

    @Test
    fun `they stand as drawn, the one with the focus larger, in a cookie`() {
        show()
        focus("second")

        assertNear(Rect(520f, 420f, 712f, 612f), shape(Rect(424f, 300f, 808f, 650f), "Maya"))
        assertTrue(tv.colorAt(Offset(540f, 436f)) == avatarColor("Maya")) // Out of a circle, in the square.
        assertNear(Rect(544f, 660f, 688f, 740f), tv.drawn(Rect(424f, 640f, 808f, 800f)) { it == SysColor.primaryContainer }, 3f)

        assertNear(Rect(881f, 396f, 1119f, 631f), shape(Rect(808f, 300f, 1192f, 650f), "Living room"), 2f)
        assertTrue(upright())
        assertNear(Rect(880f, 660f, 1120f, 740f), tv.drawn(Rect(808f, 640f, 1192f, 745f)) { it == SysColor.inverseSurface }, 3f)
        assertEquals(748f to 780f, tv.bounds("address").run { top to bottom })

        val add = Rect(1192f, 300f, 1576f, 650f)
        assertNear(Rect(1288f, 420f, 1480f, 612f), tv.drawn(add) { it == SysColor.surfaceContainerHigh })
        assertNear(Rect(1340f, 484f, 1428f, 548f), tv.drawn(add) { it == SysColor.onSurfaceVariant }, 2f)
        tv.savePicture("accounts")
        listOf("maya", "second", "add").forEach { assertEquals(384f to 384f, tv.bounds(it).run { width to height }, it) }
    }

    @Test
    fun `without the focus it is a circle, and has no address`() {
        show()
        focus("maya")

        assertNear(slot.deflate(24f), shape(Rect(808f, 300f, 1192f, 650f), "Living room"))
        assertEquals(748f, tv.bounds("address").top)
        assertEquals(616f, tv.bounds("address").center.x, 1f)
    }

    @Test
    fun `the one in use is a cookie too with the focus, its name white with its own corners`() {
        show()
        focus("maya")

        assertEquals(240f, shape(Rect(424f, 300f, 808f, 650f), "Maya").width, 4f)
        val pill = tv.drawn(Rect(424f, 640f, 808f, 745f)) { it == SysColor.inverseSurface }
        assertEquals(SysColor.inverseSurface, tv.colorAt(pill.topLeft + Offset(12f, 12f)))
    }

    @Test
    fun `it turns by a lobe as the focus comes, and goes on turning while it is busy`() {
        show()
        focus("maya")
        tv.compose.mainClock.autoAdvance = false
        tv.compose.onNodeWithTag("second").requestFocus()
        tv.compose.mainClock.advanceTimeBy(100)
        assertTrue(!upright(), "on its way")
        tv.compose.mainClock.advanceTimeBy(2_000)
        assertTrue(upright(), "there")

        tv.compose.runOnIdle { busy = true }
        tv.compose.waitForIdle()
        val turned = (1..8).count { // It stands upright every 20°, about every quarter of a second.
            tv.compose.mainClock.advanceTimeBy(100)
            !upright()
        }
        assertTrue(turned >= 5, "busy: $turned of 8")
    }

    @Test
    fun `a name and an address too long for it end in an ellipsis`() {
        second = Account("long", "N".repeat(60), "a".repeat(60) + "@example.com", null)
        show()
        focus("second")

        assertEquals(384f, tv.bounds("second").width)
        assertNear(Rect(808f, 660f, 1192f, 740f), tv.drawn(Rect(700f, 640f, 1290f, 745f)) { it == SysColor.inverseSurface })
        assertTrue(tv.bounds("address").width <= 384f)
        assertEquals(748f to 780f, tv.bounds("address").run { top to bottom })
    }

    @Test
    fun `it is one thing to choose, read once`() {
        show()
        focus("second")
        tv.press(Key.DirectionCenter)
        focus("add")
        tv.press(Key.DirectionCenter)

        assertEquals(listOf("living-room", "add"), chosen)
        tv.compose.onNodeWithTag("maya").assertIsSelected().assertContentDescriptionEquals("Maya, maya@example.com")
        tv.compose.onNodeWithTag("add").assertHasClickAction().assertContentDescriptionEquals("Add account")
        assertTrue(tv.isOneToRead("maya") && tv.isOneToRead("add"))
        fun SemanticsNode.met(): Int = 1 + if (config.isClearingSemantics) 0 else children.sumOf { it.met() }
        assertTrue(tv.compose.onNodeWithTag("maya", useUnmergedTree = true).fetchSemanticsNode().met() <= 2)
    }
}
