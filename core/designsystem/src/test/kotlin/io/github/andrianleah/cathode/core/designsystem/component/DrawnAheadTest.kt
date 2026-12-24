package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.testing.TvRule
import java.lang.Character.UnicodeScript
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DrawnAheadTest {
    @get:Rule val tv = TvRule()

    private fun PixelMap.isBlack() = (0 until height step 3).all { y -> (0 until width step 3).all { x -> this[x, y] == Color.Black } }

    private val isThere get() = tv.placed(hasTestTag("drawn ahead")).isNotEmpty()

    @Test
    fun `each kind is drawn, one more with each frame, under the black`() {
        val drawn = mutableListOf<Int>()
        val kinds = List(3) { kind ->
            @Composable { Box(Modifier.size(200.dp).background(Color.White).drawBehind { drawn += kind }) }
        }
        val clock = tv.compose.mainClock
        clock.autoAdvance = false
        tv.show { CathodeTheme { DrawnAhead(kinds) } }
        val made = List(5) {
            clock.advanceTimeByFrame()
            assertTrue(tv.screen().isBlack())
            drawn.toSet().size
        }
        assertEquals(3, made.last())
        assertEquals(made.sorted().distinct(), made.distinct())
        assertTrue(made.zipWithNext().all { (before, after) -> after - before <= 1 }, "$made")
    }

    @Test
    fun `each is drawn on the pixels, and then between them, cut by the edge at its left and by that above, as what moves is`() {
        val clock = tv.compose.mainClock
        clock.autoAdvance = false
        tv.show { CathodeTheme { DrawnAhead(listOf { Box(Modifier.testTag("kind").size(200.dp).background(Color.White)) }) } }
        val places = List(100) { clock.advanceTimeBy(20).run { if (isThere) tv.bounds("kind").topLeft else null } }.filterNotNull().distinct()
        assertEquals(listOf(Offset.Zero, Offset(-20.5f, 0.5f), Offset(0.5f, -20.5f)), places.map { it - places.first() })
        assertTrue(places.first().run { x > 0 && y > 0 }) // The edge is one of the app's own: at the screen's there is nothing to cut.
    }

    @Test
    fun `at each start there is something Android has not kept a program for`() {
        val starts = List(40) { newMix() }
        assertTrue(starts.distinct().size >= 39, "$starts")
    }

    @Test
    fun `the fonts of other alphabets are opened as the app starts, and not by the thread that draws`() {
        val openedBy = mutableMapOf<UnicodeScript, Thread>()
        runBlocking { openFonts { text -> text.codePoints().forEach { openedBy[UnicodeScript.of(it)] = Thread.currentThread() } } }
        val alphabets = listOf(
            UnicodeScript.HAN, UnicodeScript.HANGUL, UnicodeScript.THAI, UnicodeScript.DEVANAGARI, UnicodeScript.ARABIC,
            UnicodeScript.CYRILLIC,
        )
        assertEquals(emptyList(), alphabets - openedBy.keys)
        assertTrue(Thread.currentThread() !in openedBy.values)
    }

    @Test
    fun `nobody meets what the app draws ahead, and soon it is gone`() {
        val clock = tv.compose.mainClock
        clock.autoAdvance = false
        tv.show {
            CathodeTheme {
                DrawnAhead()
                val own = remember { FocusRequester() }
                LaunchedEffect(Unit) { own.requestFocus() }
                Box(Modifier.fillMaxSize().testTag("page").focusRequester(own).focusable())
            }
        }
        repeat(60) {
            clock.advanceTimeByFrame()
            if (it % 4 == 0) assertTrue(tv.screen().isBlack(), "frame $it")
        }
        listOf(Key.DirectionDown, Key.DirectionRight, Key.DirectionUp, Key.DirectionLeft).forEach {
            tv.press(it)
            tv.compose.onNodeWithTag("page").assertIsFocused()
        }
        tv.compose.onAllNodes(hasClickAction()).assertCountEquals(0) // As a service hears the page.
        assertTrue(isThere)
        clock.advanceTimeBy(2_000)
        assertFalse(isThere)
    }

    @Test
    fun `a setting's rows are among them, one whose switch turns, and the small Home`() {
        val clock = tv.compose.mainClock
        clock.autoAdvance = false
        tv.show { CathodeTheme { DrawnAhead() } }
        val states = mutableSetOf<ToggleableState>()
        repeat(60) {
            clock.advanceTimeByFrame()
            states += tv.placed(isToggleable()).map { it.config[SemanticsProperties.ToggleableState] }
        }
        assertEquals(setOf(ToggleableState.Off, ToggleableState.On), states)
        assertEquals(1, tv.placed(hasTestTag("small Home")).size)
    }

    @Test
    fun `its picture is a picture like the videos', with nothing to see through`() {
        val context = RuntimeEnvironment.getApplication()
        val request = ImageRequest.Builder(context).data(SAMPLE_PICTURE).build()
        val result = runBlocking { SingletonImageLoader.get(context).execute(request) }
        assertFalse(assertIs<SuccessResult>(result).image.toBitmap().hasAlpha())
    }
}
