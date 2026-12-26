package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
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

/** The rows of drawings 28 and 29 where they have them, in their px. */
@RunWith(RobolectricTestRunner::class)
class ListRowTest {
    @get:Rule val tv = TvRule()

    private var who by mutableStateOf("Maya")
    private var chosen by mutableStateOf("")
    private var compact by mutableStateOf(true)
    private var skip by mutableStateOf("Skip sponsors automatically")
    private val pressed = mutableListOf<String>()

    private fun show() = tv.show {
        CathodeTheme {
            Column(Modifier.offset(88.dp, 76.dp)) {
                Row("accounts", "Accounts", Trailing.Value(who))
                Row("language", "Language", Trailing.Value("English"))
                Row("compact", "Compact cards", Trailing.Switch(compact)) { compact = !compact }
                Row("skip", skip, Trailing.Switch(false))
                Row("phone", "Link a phone", Trailing.Value(""))
                Row("about", "About", Trailing.None)
            }
        }
    }

    @Composable
    private fun Row(tag: String, label: String, trailing: Trailing, onPress: () -> Unit = {}) = ListRow(
        label, trailing, { pressed += tag; onPress() }, Modifier.testTag(tag), chosen = chosen == tag,
    )

    private fun focus(tag: String) {
        tv.compose.onNodeWithTag(tag).requestFocus()
        tv.compose.waitForIdle()
    }

    // Where a row's value may begin and where its arrow does: the edges of the letters before have the same greys.
    private val valueStart = 200f
    private val arrowStart = 805f
    private val arrow = Rect(833f, 38f, 846f, 59f)

    /** What a row draws of a colour from [from] on, in px of the row. */
    private fun drawn(tag: String, color: Color, from: Float = 0f): Rect {
        val row = tv.bounds(tag)
        return tv.drawn(row.copy(left = row.left + from)) { it == color }.translate(-row.topLeft)
    }

    private fun at(tag: String, x: Float, y: Float) = tv.colorAt(tv.bounds(tag).topLeft + Offset(x, y))

    private fun layout(text: String): TextLayoutResult {
        val found = mutableListOf<TextLayoutResult>()
        tv.compose.onNode(hasText(text), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(found)) }
        return found.single()
    }

    @Test
    fun `at rest it is its words on black, those at its end in grey`() {
        show()
        focus("compact")
        assertEquals(Rect(176f, 152f, 1072f, 248f), tv.bounds("accounts"))
        assertEquals(Rect(176f, 248f, 1072f, 344f), tv.bounds("language"))

        val label = drawn("accounts", SysColor.onSurface)
        assertEquals(33f, label.left, 2f)
        assertTrue(label.right < 170f)
        val value = drawn("accounts", SysColor.onSurfaceVariant, valueStart)
        assertEquals(724f, value.left, 3f)
        assertNear(arrow, drawn("accounts", SysColor.onSurfaceVariant, arrowStart), 2f)
        assertNear(arrow, drawn("phone", SysColor.onSurfaceVariant, valueStart), 2f)
        listOf(Offset(12f, 48f), Offset(448f, 48f), Offset(884f, 48f), Offset(448f, 3f)).forEach {
            assertEquals(Color.Black, at("accounts", it.x, it.y))
        }
        assertTrue(runCatching { drawn("about", SysColor.onSurfaceVariant, valueStart) }.isFailure)
    }

    @Test
    fun `with the focus it is white and round, and all its words are dark`() {
        show()
        focus("accounts")

        assertNear(Rect(0f, 0f, 896f, 96f), drawn("accounts", SysColor.inverseSurface))
        assertEquals(Color.Black, at("accounts", 12f, 12f))
        assertTrue(drawn("accounts", SysColor.inverseOnSurface).left < 40f)
        assertEquals(724f, drawn("accounts", SysColor.inverseOnSurface, valueStart).left, 3f)
        assertNear(arrow, drawn("accounts", SysColor.inverseOnSurface, arrowStart), 2f)
    }

    @Test
    fun `chosen it is deep red with large corners, white with the same once it has the focus too`() {
        chosen = "language"
        show()
        focus("about")

        assertNear(Rect(0f, 0f, 896f, 96f), drawn("language", SysColor.primaryContainer))
        assertEquals(SysColor.primaryContainer, at("language", 12f, 12f))
        assertEquals(Color.Black, at("language", 4f, 4f))
        assertTrue(drawn("language", SysColor.onPrimaryContainer).left < 40f)
        assertEquals(700f, drawn("language", SysColor.onPrimaryContainer, valueStart).left, 3f)
        assertNear(arrow, drawn("language", SysColor.onPrimaryContainer, arrowStart), 2f)

        focus("language")
        assertNear(Rect(0f, 0f, 896f, 96f), drawn("language", SysColor.inverseSurface))
        assertEquals(SysColor.inverseSurface, at("language", 12f, 12f))
        assertEquals(Color.Black, at("language", 4f, 4f))
    }

    @Test
    fun `the longest words end in an ellipsis, and what is at the end stays there`() {
        skip = "W".repeat(80)
        who = "M".repeat(60)
        show()
        focus("about")

        assertNear(Rect(760f, 16f, 864f, 80f), drawn("skip", SysColor.outline, from = 750f))
        assertTrue(drawn("skip", SysColor.onSurface).right <= 744f)
        assertNear(arrow, drawn("accounts", SysColor.onSurfaceVariant, arrowStart), 2f)
        assertTrue(drawn("accounts", SysColor.onSurfaceVariant, valueStart).left > 340f)
        assertTrue(layout(skip).isLineEllipsized(0) && layout(who).isLineEllipsized(0))
        assertTrue(!layout("Accounts").isLineEllipsized(0))
        assertEquals(96f, tv.bounds("skip").height)
    }

    @Test
    fun `it is one thing to read, with what it is set to`() {
        show()
        focus("about")

        fun says(tag: String, words: String, role: Role) = tv.compose.onNodeWithTag(tag)
            .assertContentDescriptionEquals(words)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, role))
        says("language", "Language, English", Role.Button)
        says("phone", "Link a phone", Role.Button)
        says("about", "About", Role.Button)
        says("compact", "Compact cards", Role.Switch).assertIsOn()
        says("skip", "Skip sponsors automatically", Role.Switch).assertIsOff()
        listOf("accounts", "language", "compact", "skip", "phone", "about").forEach { tag ->
            assertTrue(tv.isOneToRead(tag), tag)
            val merged = tv.compose.onNodeWithTag(tag).fetchSemanticsNode()
            assertEquals(null, merged.config.getOrNull(SemanticsProperties.Text), tag)
        }
    }

    @Test
    fun `OK does it once, however long it is held`() {
        show()
        focus("compact")
        tv.hold(Key.DirectionCenter, 2_000)
        tv.compose.waitForIdle()
        assertEquals(listOf("compact"), pressed.toList())
        tv.compose.onNodeWithTag("compact").assertIsOff()

        focus("language")
        tv.hold(Key.DirectionCenter, 2_000)
        focus("about")
        tv.press(Key.DirectionCenter)
        assertEquals(listOf("compact", "language", "about"), pressed.toList())
    }

    @Test
    fun `they look as drawn`() {
        show()
        focus("compact")
        tv.savePicture("list-rows")
        chosen = "language"
        focus("about")
        tv.savePicture("list-rows-chosen")
    }
}
