package io.github.andrianleah.cathode.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.isOneToRead
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The keyboard and its suggestions where drawing 5 has them, under the remote. */
@RunWith(RobolectricTestRunner::class)
class KeyboardTest {
    @get:Rule val tv = TvRule()

    private var words by mutableStateOf("")
    private var suggestions by mutableStateOf(
        listOf(Suggestion("cabin by hand", past = true), Suggestion("rain on a window", past = true), Suggestion("cable car", past = false)),
    )

    /** What was asked of the page, in turn, and the keys the keyboard had no use for. */
    private val done = mutableListOf<String>()
    private val passed = mutableListOf<Key>()

    /** What Cathode speaks, on this Italian TV. */
    private var speaks by mutableStateOf(Locale.ENGLISH)

    private fun show(voice: Boolean = true, onEnd: () -> Unit = {}) = tv.show {
        DisposableEffect(Unit) { onDispose(onEnd) }
        InCathodes(speaks) {
            Box(
                Modifier.padding(start = 88.dp, top = 104.dp, end = 48.dp).onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) passed += event.key
                    false
                },
            ) {
                Keyboard(
                    rememberKeyboardState(voice),
                    words,
                    suggestions,
                    onType = { words += it },
                    onErase = { done += "erase" },
                    onChoose = { done += "search $it" },
                    onForget = { gone -> suggestions -= gone },
                    onAndroidKeyboard = { done += "Android's" },
                    onVoice = { done += "voice" },
                )
            }
        }
    }

    @Composable
    private fun InCathodes(locale: Locale, content: @Composable () -> Unit) = CathodeTheme { WithLanguage(locale, content) }

    private fun assertOn(says: String) = tv.compose.onNode(isFocused()).assertContentDescriptionEquals(says)

    private fun left(times: Int = 1) = tv.press(Key.DirectionLeft, times)
    private fun right(times: Int = 1) = tv.press(Key.DirectionRight, times)
    private fun up(times: Int = 1) = tv.press(Key.DirectionUp, times)
    private fun down(times: Int = 1) = tv.press(Key.DirectionDown, times)
    private fun ok() = tv.press(Key.DirectionCenter)

    private fun exists(says: String) = tv.placed(hasContentDescription(says)).size == 1

    @Test
    fun `it opens on g, in the middle, and its keys stand as drawn`() {
        show()
        assertOn("g")
        assertEquals(Rect(176f, 208f, 256f, 288f), tv.bounds("key 0 0"))
        assertEquals(Rect(1056f, 384f, 1136f, 464f), tv.bounds("key 2 10"))
        assertEquals(Rect(440f, 472f, 872f, 552f), tv.bounds("key 3 3")) // The space bar.
        assertEquals(Pair(1168f, 208f), tv.bounds("suggestion 0").run { left to top })
        assertEquals(384f, tv.bounds("suggestion 2").top)
    }

    @Test
    fun `its lines come one with each frame, first the one you are on, each in its place`() {
        val clock = tv.compose.mainClock
        clock.autoAdvance = false
        show()
        val place = tv.bounds("key 1 0")
        val come = List(8) {
            List(4) { row -> tv.placed(hasTestTag("key $row 0")).size }.also { clock.advanceTimeByFrame() }
        }
        assertEquals(listOf(0, 1, 0, 0), come.first())
        assertEquals(listOf(1, 1, 1, 1), come.last())
        assertTrue(come.zipWithNext { before, now -> now.sum() - before.sum() }.all { it in 0..1 }, "$come")
        assertEquals(place, tv.bounds("key 1 0"))
        assertOn("g")
    }

    @Test
    fun `OK types the key you are on`() {
        show()
        ok()
        right()
        ok()
        down(2)
        ok()
        assertEquals("gh ", words)
    }

    @Test
    fun `Left goes to the key before, and from the first to the page around`() {
        show()
        left(4)
        assertOn("a")
        assertEquals(emptyList(), passed)
        left()
        assertOn("a")
        assertEquals(listOf(Key.DirectionLeft), passed)
    }

    @Test
    fun `Right goes to the next key, then to the suggestion on its line, and Left back to the line's last key`() {
        show()
        right(6)
        assertOn("&")
        right()
        assertOn("rain on a window")
        down()
        assertOn("cable car")
        left()
        assertOn("?")
    }

    @Test
    fun `a line without a suggestion leads to the last one, and with none at all Right stays`() {
        show()
        down(2)
        right(3)
        assertOn("Erase")
        right()
        assertOn("cable car")

        left()
        suggestions = emptyList()
        right()
        assertOn("?")
    }

    @Test
    fun `Up and Down go to the key over or under it, and back from the space bar to the one you came from`() {
        show()
        down()
        assertOn("b")
        down()
        assertOn("Space")
        up()
        assertOn("b")
        right(2)
        down()
        assertOn("Space")
        up()
        assertOn("m")
        up(2)
        assertOn("u")
        up()
        assertOn("u")
        assertEquals(emptyList(), passed)
    }

    @Test
    fun `Down from the last line is for the page`() {
        show()
        down(3)
        assertOn("Space")
        assertEquals(listOf(Key.DirectionDown), passed)

        up()
        right(6)
        assertOn("?")
        right()
        down()
        assertOn("cable car")
        assertEquals(listOf(Key.DirectionDown, Key.DirectionDown), passed)
    }

    @Test
    fun `OK on a suggestion searches for it`() {
        show()
        right(7)
        ok()
        assertEquals(listOf("search rain on a window"), done.toList())
    }

    @Test
    fun `only a past search has a button to take it off, and only with the focus`() {
        show()
        assertTrue(!exists("Remove rain on a window"))
        right(7)
        assertTrue(exists("Remove rain on a window") && !exists("Remove cabin by hand"))
        assertEquals(tv.bounds("suggestion 1").run { right + 8f to top }, tv.bounds("forget 1").run { left to top })
        right()
        assertOn("Remove rain on a window")
        listOf(Key.DirectionRight, Key.DirectionUp, Key.DirectionDown).forEach(tv::press)
        assertOn("Remove rain on a window")
        assertEquals(emptyList(), passed)
        left()
        assertOn("rain on a window")

        down()
        right()
        assertOn("cable car")
    }

    @Test
    fun `taken off, the one that takes its place has the focus, then the one before, then the keys`() {
        show()
        suggestions = suggestions.take(2)
        right(7)
        right()
        ok()
        assertOn("cabin by hand")
        right()
        ok()
        assertEquals(emptyList(), suggestions)
        assertOn("-")
    }

    @Test
    fun `the first taken off, the next one has the focus`() {
        show()
        up()
        right(7)
        assertOn("cabin by hand")
        right()
        ok()
        assertOn("rain on a window")
    }

    @Test
    fun `suggestions that come while you are on them leave you there`() {
        show()
        right(7)
        suggestions = listOf("one", "two", "three", "four").map { Suggestion(it, past = false) }
        assertOn("two")
        suggestions = suggestions.take(1)
        assertOn("one")
    }

    @Test
    fun `a held arrow stops at the edge`() {
        show()
        tv.hold(Key.DirectionRight, 3_000)
        assertOn("&")
        tv.hold(Key.DirectionLeft, 3_000)
        assertOn("a")
        tv.hold(Key.DirectionDown, 3_000)
        assertOn("Speak")
        assertEquals(emptyList(), passed)
    }

    @Test
    fun `a held OK repeats on Erase alone, ten times a second`() {
        show()
        tv.hold(Key.DirectionCenter, 1_500)
        assertEquals("g", words)

        down(2)
        right(3)
        ok()
        assertEquals(1, done.size)
        done.clear()
        tv.hold(Key.DirectionCenter, 1_500) // Android repeats a key after half a second.
        assertTrue(done.size in 9..11, "${done.size}")
        ok()
        assertTrue(done.size in 10..12, "${done.size}")
    }

    @Test
    fun `a real keyboard types too, wherever you are`() {
        show()
        listOf(Key.C, Key.A, Key.Spacebar, Key.Two).forEach(tv::press)
        assertEquals("ca 2", words)
        assertOn("g")
        right(7)
        tv.press(Key.B)
        tv.press(Key.Backspace)
        assertEquals("ca 2b", words)
        assertEquals(listOf("erase"), done.toList())
    }

    @Test
    fun `Enter searches for what a real keyboard has just typed, and is OK once an arrow was pressed`() {
        show()
        listOf(Key.C, Key.A, Key.Enter).forEach(tv::press)
        assertEquals("ca" to listOf("search ca"), words to done.toList())
        right()
        tv.press(Key.Enter)
        assertEquals("cah" to listOf("search ca"), words to done.toList())
    }

    @Test
    fun `digits and accents take the letters' place, and their key brings those back`() {
        show()
        tv.compose.onNodeWithTag("key 3 9").assertContentDescriptionEquals("Digits and signs")
        down(2)
        right(2)
        ok()
        assertOn("Letters")
        assertTrue(exists("~") && !exists("q"))
        left()
        assertOn("Accents")
        ok()
        assertOn("Letters")
        assertTrue(exists("ß") && !exists("~"))
        tv.compose.onNodeWithTag("key 3 9").assertContentDescriptionEquals("Digits and signs")
        ok()
        assertTrue(exists("q"))
    }

    @Test
    fun `the globe goes round the letters and leaves digits and accents`() {
        show()
        down(2)
        right(1)
        ok()
        assertTrue(exists("ß"))
        left(3)
        assertOn("Next letters")
        ok()
        assertOn("Next letters")
        assertTrue(exists("ы") && exists("ъ") && !exists("Accents"))
        assertEquals(Rect(440f, 472f, 960f, 552f), tv.bounds("key 3 3"))
        ok()
        assertTrue(exists("ї") && !exists("ы"))
        ok()
        assertTrue(exists("q") && exists("Accents"))
    }

    @Test
    fun `it opens on the letters of Cathode's language`() {
        speaks = Locale.forLanguageTag("uk")
        show()
        assertOn("п")
        assertTrue(exists("ґ"))
    }

    @Test
    fun `another language brings its letters, also where the keyboard was open before`() {
        show()
        assertOn("g")
        speaks = Locale.forLanguageTag("ru")
        assertTrue(exists("ы") && !exists("q"))
        tv.restore()
        assertTrue(exists("ы") && !exists("q"))
    }

    @Test
    fun `voice and Android's keyboard are the page's`() {
        show()
        down(2)
        left()
        assertOn("Android's keyboard")
        ok()
        left(2)
        assertOn("Speak")
        ok()
        assertEquals(listOf("Android's", "voice"), done.toList())
    }

    @Test
    fun `without a recogniser there is no voice key, and the space bar takes its room`() {
        show(voice = false)
        assertTrue(!exists("Speak"))
        assertEquals(176f, tv.bounds("key 3 0").left)
        assertEquals(Rect(352f, 472f, 872f, 552f), tv.bounds("key 3 2"))
    }

    @Test
    fun `Android stops the app, and it is as you left it`() {
        show()
        down(2)
        right(2)
        ok()
        up()
        assertOn("?")
        tv.restore()
        tv.compose.onNodeWithTag("key 2 9").assertIsFocused()
        assertTrue(exists("~"))
    }

    @Test
    fun `stopped on a suggestion it comes back on it, or beside it while there are none yet`() {
        var keeps = true
        show { if (!keeps) suggestions = emptyList() }
        right(7)
        down()
        tv.compose.onNodeWithTag("suggestion 2").assertIsFocused()
        tv.restore()
        tv.compose.onNodeWithTag("suggestion 2").assertIsFocused()

        val all = suggestions
        keeps = false
        tv.restore()
        tv.compose.onNodeWithTag("key 2 10").assertIsFocused()
        suggestions = all
        tv.compose.onNodeWithTag("key 2 10").assertIsFocused()
    }

    @Test
    fun `each key is one thing to a service that reads the screen`() {
        show()
        listOf("key 0 0", "key 3 0", "key 3 3", "key 3 10", "suggestion 0").forEach { assertTrue(tv.isOneToRead(it), it) }
    }
}
