package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import androidx.compose.ui.geometry.Size as Area

/** Drawing 16's settings and a long column of languages, where the drawings have them, in px. */
@RunWith(RobolectricTestRunner::class)
class OptionTest {
    @get:Rule val tv = TvRule()

    private val screen = Rect(0f, 0f, 1920f, 1080f)
    private val white = { colour: Color -> colour == SysColor.inverseSurface }
    private val deepRed = { colour: Color -> colour == SysColor.primaryContainer }
    private val rows = listOf(
        "Quality" to listOf("Auto (2160p)", "1440p", "1080p", "720p", "480p", "360p", "240p", "144p"),
        "Speed" to listOf("0.75×", "Normal", "1.25×", "1.5×", "2×"),
        "Audio track" to listOf("English", "Italian", "German"),
    )
    private val chosen = mutableStateListOf(0, 1, 0)
    private val entry = FocusRequester()

    private fun showRows() {
        tv.show {
            CathodeTheme {
                Column(Modifier.offset(568.dp, 108.dp).width(Size.pane), Arrangement.spacedBy(28.dp)) {
                    rows.forEachIndexed { row, (label, options) ->
                        OptionRow(
                            label, options, chosen[row], { chosen[row] = it },
                            Modifier.testTag(label).then(if (row == 0) Modifier.focusRequester(entry) else Modifier),
                        )
                    }
                }
            }
        }
        enter()
    }

    private fun enter() {
        tv.compose.runOnIdle { entry.requestFocus() }
        tv.compose.waitForIdle()
    }

    private fun bounds(option: String): Rect {
        val node = tv.compose.onNode(hasText(option) and isSelectable()).fetchSemanticsNode()
        return Rect(node.positionInRoot, Offset(node.positionInRoot.x + node.size.width, node.positionInRoot.y + node.size.height))
    }

    private fun assertFocused(option: String) = tv.compose.onNode(hasText(option) and isSelectable()).assertIsFocused().let { }

    private fun at(x: Float, y: Float) = tv.colorAt(Offset(x, y))

    @Test
    fun `everything stands where the drawing has it`() {
        showRows()

        assertNear(Rect(1136f, 272f, 1389f, 352f), bounds("Auto (2160p)"), px = 3f)
        assertNear(Rect(1281f, 464f, 1456f, 544f), bounds("Normal"), px = 3f)
        assertNear(Rect(1136f, 656f, 1309f, 736f), bounds("English"), px = 3f)
        assertEquals(4f, bounds("1440p").left - bounds("Auto (2160p)").right)
        listOf("Quality" to 216f, "Speed" to 408f, "Audio track" to 600f).forEach { (label, top) ->
            assertEquals(Rect(1136f, top, 1856f, top + 136f), tv.bounds(label))
        }
    }

    @Test
    fun `the focus is white, what is chosen deep red, and squarer`() {
        showRows()

        val auto = bounds("Auto (2160p)")
        assertNear(auto, tv.drawn(auto, white))
        assertEquals(Color.Black, at(auto.left + 3, auto.top + 3))
        assertEquals(SysColor.inverseSurface, at(auto.left + 9, auto.top + 9)) // Outside a round end's circle.
        val normal = bounds("Normal")
        assertNear(normal, tv.drawn(screen.copy(bottom = 600f), deepRed))
        assertEquals(SysColor.primaryContainer, at(normal.left + 9, normal.top + 9))

        tv.press(Key.DirectionRight)

        assertFocused("1440p")
        val other = bounds("1440p")
        assertNear(other, tv.drawn(other, white))
        assertEquals(Color.Black, at(other.left + 9, other.top + 9))
        assertEquals(SysColor.primaryContainer, at(auto.left + 9, auto.top + 9))
    }

    @Test
    fun `OK chooses, and the focus stays`() {
        showRows()
        tv.press(Key.DirectionRight, times = 2)
        tv.press(Key.DirectionCenter)

        assertEquals(2, chosen[0])
        assertFocused("1080p")
        tv.compose.onNode(hasText("1080p") and isSelectable()).assertIsSelected()
        tv.compose.onNode(hasText("Auto (2160p)") and isSelectable()).assertIsNotSelected()
        assertEquals(SysColor.inverseSurface, at(bounds("1080p").left + 9, bounds("1080p").top + 9))
    }

    @Test
    fun `up and down change the setting, and land on what is chosen`() {
        showRows()
        tv.press(Key.DirectionRight, times = 3)
        tv.press(Key.DirectionDown)
        assertFocused("Normal")

        tv.press(Key.DirectionDown)
        assertFocused("English")

        tv.press(Key.DirectionUp, times = 2)
        assertFocused("Auto (2160p)")
    }

    @Test
    fun `only the setting with the focus has its name in white`() {
        showRows()
        fun name(top: Float) = Rect(1136f, top, 1400f, top + 44f)

        tv.drawn(name(216f)) { it == SysColor.onSurface }
        tv.drawn(name(408f)) { it == SysColor.onSurfaceVariant }
        assertTrue(runCatching { tv.drawn(name(408f)) { it.red > 0.7f } }.isFailure)

        tv.press(Key.DirectionDown)

        tv.drawn(name(408f)) { it == SysColor.onSurface }
        assertTrue(runCatching { tv.drawn(name(216f)) { it.red > 0.7f } }.isFailure)
    }

    @Test
    fun `a row goes on under a fade, and the option with the focus is clear of it`() {
        showRows()
        fun end() = Rect(1840f, 272f, 1920f, 352f)

        rows[0].second.drop(1).forEach { option ->
            tv.press(Key.DirectionRight)
            assertFocused(option)
            val drawn = bounds(option)
            val last = option == "144p"
            assertTrue(drawn.right <= (if (last) 1856f else 1736f) + 1 && drawn.left >= 1136f + 119, "$option at $drawn")
            assertNear(drawn, tv.drawn(drawn, white))
            assertTrue(runCatching { tv.drawn(end()) { it.red > 0.15f } }.isFailure || last)
        }
        // Back at its start nothing lies on the first one.
        tv.press(Key.DirectionLeft, times = 7)
        assertNear(Rect(1136f, 272f, 1389f, 352f), tv.drawn(Rect(1136f, 272f, 1400f, 352f), white), px = 3f)
    }

    @Test
    fun `a chosen option far along the row shows from the start`() {
        chosen[0] = 6
        showRows()

        assertFocused("240p")
        assertTrue(bounds("240p").run { left >= 1255f && right <= 1737f })
    }

    @Test
    fun `a name longer than the row ends in dots, clear of the fades`() {
        tv.show {
            CathodeTheme {
                OptionRow(
                    "Audio track", listOf("English", "English (United States), described for those who cannot see it", "Italian"), 1, {},
                    Modifier.width(Size.pane).focusRequester(entry),
                )
            }
        }
        enter()

        assertNear(Rect(120f, 56f, 600f, 136f), tv.drawn(Rect(0f, 56f, 720f, 136f), white), px = 2f)
    }

    private var language by mutableIntStateOf(0)

    private fun showLanguages(count: Int) {
        tv.show {
            CathodeTheme {
                OptionColumn(
                    List(count) { "Language $it" }, language, { language = it },
                    Modifier.offset(568.dp, 108.dp).width(Size.pane).height(432.dp).testTag("languages").focusRequester(entry),
                )
            }
        }
        enter()
    }

    @Test
    fun `a column has its options under each other`() {
        showLanguages(count = 4)

        assertEquals(listOf(216f, 304f, 392f, 480f), (0..3).map { bounds("Language $it").top })
        assertEquals(1136f, bounds("Language 2").left)
        assertFocused("Language 0")
        tv.press(Key.DirectionDown, times = 5)
        assertFocused("Language 3")
        tv.press(Key.DirectionCenter)
        assertEquals(3, language)
    }

    @Test
    fun `a long one starts on the chosen one, and has only those that show`() {
        language = 100
        showLanguages(count = 120)

        assertFocused("Language 100")
        assertTrue(bounds("Language 100").run { top >= 216f + 159 && bottom <= 1080f - 159 })
        val there = tv.compose.onAllNodes(isSelectable() and hasAnyAncestor(hasTestTag("languages"))).fetchSemanticsNodes().size
        assertTrue(there <= 14, "$there options")

        tv.press(Key.DirectionDown, times = 30)
        assertFocused("Language 119")
        assertEquals(1080f, bounds("Language 119").bottom, 1f)
        assertNear(bounds("Language 119"), tv.drawn(bounds("Language 119"), white))

        tv.press(Key.DirectionUp, times = 5)
        val focused = bounds("Language 114")
        assertNear(focused, tv.drawn(focused, white))
        assertTrue(focused.top >= 216f + 159, "$focused")
    }

    private val on = mutableStateListOf(1, 3)

    private fun showLists() {
        tv.show {
            CathodeTheme {
                OptionColumn(
                    listOf("Watch later", "Night skies", "Quiet evenings", "A list with a name that goes on for longer than there is room"), on.toSet(),
                    { if (!on.remove(it)) on += it },
                    Modifier.offset(568.dp, 108.dp).width(Size.pane).height(432.dp).testTag("lists").focusRequester(entry),
                )
            }
        }
        enter()
    }

    private fun list(name: String) = tv.compose.onNode(hasText(name, substring = true) and isToggleable())

    private fun listBounds(name: String) = list(name).fetchSemanticsNode().run { Rect(positionInRoot, Area(size.width.toFloat(), size.height.toFloat())) }

    @Test
    fun `of several that can all be on, those that are have a check, as drawn`() {
        showLists()

        list("Watch later").assertIsFocused().assertIsOff()
        list("Night skies").assertIsOn()
        assertNear(Rect(1136f, 216f, 1373f, 296f), listBounds("Watch later"), px = 3f)
        assertNear(Rect(1136f, 304f, 1418f, 384f), listBounds("Night skies"), px = 3f)
        val night = listBounds("Night skies")
        assertNear(night, tv.drawn(night, deepRed))
        assertNear(Rect(1352f, 334f, 1380f, 354f), tv.drawn(Rect(1342f, 312f, 1410f, 376f)) { it == SysColor.onPrimaryContainer }, px = 5f)
        val long = listBounds("A list")
        assertEquals(1856f, long.right, 1f)
        assertNear(Rect(1790f, 510f, 1818f, 530f), tv.drawn(Rect(1784f, 488f, 1850f, 552f)) { it == SysColor.onPrimaryContainer }, px = 5f)
    }

    @Test
    fun `OK checks one and unchecks it, whatever the others are, and the focus stays`() {
        showLists()
        tv.press(Key.DirectionCenter)
        assertEquals(setOf(0, 1, 3), on.toSet())
        list("Watch later").assertIsFocused().assertIsOn()

        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter)

        assertEquals(setOf(0, 3), on.toSet())
        list("Night skies").assertIsFocused().assertIsOff()
    }

    @Test
    fun `it speaks of one to choose`() {
        showRows()

        tv.compose.onNodeWithText("Speed").assertExists()
        assertEquals(1, tv.compose.onAllNodesWithText("1440p").fetchSemanticsNodes().size)
        tv.compose.onNode(hasText("1440p") and isSelectable()).assert(
            SemanticsMatcher("is a radio button") {
                it.config.getOrNull(SemanticsProperties.Role) == Role.RadioButton
            },
        )
    }
}
