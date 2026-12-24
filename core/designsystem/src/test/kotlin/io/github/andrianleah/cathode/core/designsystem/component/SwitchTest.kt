package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import kotlin.test.assertTrue

/** The switches of drawing 28, in its px. */
@RunWith(RobolectricTestRunner::class)
class SwitchTest {
    @get:Rule val tv = TvRule()

    private var on by mutableStateOf(false)
    private var behind by mutableStateOf(Color.Black)

    private val grey = Color(0xFF808080)
    private val red = Color(0xFFE11937)

    private fun show() = tv.show {
        CathodeTheme {
            Box(Modifier.offset(100.dp, 100.dp).background(behind).padding(20.dp)) { Switch(on, Modifier.testTag("switch")) }
        }
    }

    private fun drawn(color: Color) = tv.bounds("switch").let { at -> tv.drawn(at) { it == color }.translate(-at.topLeft) }

    private fun at(x: Float, y: Float) = tv.colorAt(tv.bounds("switch").topLeft + Offset(x, y))

    private fun assertOff() {
        assertNear(Rect(0f, 0f, 104f, 64f), drawn(grey))
        listOf(Offset(52f, 1f), Offset(52f, 3f), Offset(101f, 32f)).forEach { assertEquals(grey, at(it.x, it.y), "$it") }
        listOf(Offset(52f, 5f), Offset(98f, 32f)).forEach { assertEquals(Color(0xFF333333), at(it.x, it.y), "$it") }
        // The handle, 32 px across: grey up to 16 px from its middle.
        listOf(Offset(18f, 32f), Offset(46f, 32f), Offset(32f, 18f), Offset(32f, 46f), Offset(32f, 32f)).forEach {
            assertEquals(grey, at(it.x, it.y), "$it")
        }
        listOf(Offset(14f, 32f), Offset(50f, 32f), Offset(32f, 14f), Offset(32f, 50f)).forEach {
            assertEquals(Color(0xFF333333), at(it.x, it.y), "$it")
        }
    }

    private fun assertOn() {
        assertNear(Rect(0f, 0f, 104f, 64f), drawn(red))
        assertNear(Rect(48f, 8f, 96f, 56f), drawn(Color.White))
        assertEquals(red, at(52f, 2f))
        val check = Rect(56f, 16f, 88f, 48f).translate(tv.bounds("switch").topLeft)
        assertNear(Rect(5.7f, 8.5f, 26.3f, 23.5f), tv.drawn(check) { it == red }.translate(-check.topLeft), 1.5f)
    }

    @Test
    fun `off it is an edge and a small grey handle`() {
        show()
        assertEquals(104f to 64f, tv.bounds("switch").run { width to height })
        assertOff()
        assertEquals(Color.Black, at(3f, 3f))
    }

    @Test
    fun `on it is red, with a check in its large white handle`() {
        on = true
        show()
        assertOn()
        assertEquals(Color.Black, at(3f, 3f))
    }

    @Test
    fun `on a white row it is the same`() {
        behind = SysColor.inverseSurface
        show()
        assertOff()
        tv.compose.runOnIdle { on = true }
        tv.compose.waitForIdle()
        assertOn()
        assertEquals(SysColor.inverseSurface, at(3f, 3f))
    }

    @Test
    fun `its handle goes from one end to the other, and never past the track`() {
        show()
        tv.compose.mainClock.autoAdvance = false
        tv.compose.runOnIdle { on = true }
        val middles = List(60) {
            tv.compose.mainClock.advanceTimeByFrame()
            // The handle is lighter than all there is around it, once it has left its grey.
            runCatching { tv.bounds("switch").let { at -> tv.drawn(at) { it.green > 0.9f }.translate(-at.topLeft) } }.getOrNull()
        }.filterNotNull()
        assertTrue(middles.any { it.center.x in 34f..66f }, "$middles")
        assertTrue(middles.any { it.center.x > 73f }, "it springs: $middles")
        assertTrue(middles.all { it.right < 104f && it.top > 0f }, "$middles")
        assertEquals(72f, middles.last().center.x, 1f)
    }
}
