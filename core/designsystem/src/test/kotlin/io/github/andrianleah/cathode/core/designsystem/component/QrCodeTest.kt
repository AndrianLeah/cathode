package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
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
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.get
import io.github.andrianleah.cathode.core.testing.scan
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The square where drawing 26 has it, in its px. */
@RunWith(RobolectricTestRunner::class)
class QrCodeTest {
    @get:Rule val tv = TvRule()

    private val square = Rect(1200f, 244f, 1792f, 836f)
    private var text by mutableStateOf("https://service.example/activate?code=KVQ-T")

    private fun show() = tv.show {
        CathodeTheme { Box(Modifier.offset(600.dp, 122.dp)) { QrCode(text, Modifier.testTag("qr")) } }
    }

    /** The square of the report's code, where drawing 26262 has it, with the longest link there can be. */
    @Test
    fun `the code of a report holds its longest link in modules of eight`() {
        val place = Rect(1016f, 152f, 1792f, 928f)
        val link = "https://andrianleah.github.io/cathode/report/#" + "7".repeat(1_609)
        tv.show {
            CathodeTheme { Box(Modifier.offset(508.dp, 76.dp)) { QrCode(link, size = Size.qrReport, compact = true) } }
        }
        tv.compose.waitUntil(5_000) { runCatching { tv.drawn(place.deflate(24f)) { it == SysColor.surface } }.isSuccess }

        assertEquals(link, tv.scan(place))
        assertNear(place, tv.drawn(place.inflate(20f)) { it == SysColor.onSurface })
        assertNear(place.deflate(4 * 8f), tv.drawn(place.deflate(24f)) { it == SysColor.surface })
    }

    @Test
    fun `it says once that the code is on the screen, and not before`() {
        var times = 0
        tv.compose.mainClock.autoAdvance = false
        tv.show {
            CathodeTheme { Box(Modifier.offset(600.dp, 122.dp)) { QrCode(text, onShown = { times++ }) } }
        }
        assertEquals(0, times)
        tv.compose.waitUntil(5_000) {
            tv.compose.mainClock.advanceTimeByFrame()
            times > 0
        }
        assertEquals(text, tv.scan(square))
        tv.compose.mainClock.advanceTimeBy(1_000)
        assertEquals(1, times)
    }

    private fun drawnModules() = tv.compose.waitUntil(5_000) { runCatching { modules() }.isSuccess }
    private fun modules() = tv.drawn(square.deflate(40f)) { it == SysColor.surface }

    @Test
    fun `a phone reads the address back, short or long`() {
        assertEquals(43, text.length)
        show()
        drawnModules()
        assertEquals(text, tv.scan(square))

        text = "https://service.example/activate?code=" + "K".repeat(82)
        assertEquals(120, text.length)
        tv.compose.waitUntil(5_000) { runCatching { tv.scan(square) == text }.getOrDefault(false) }
    }

    @Test
    fun `it is dark on a light square, each module of whole pixels, with four free around`() {
        show()
        drawnModules()

        assertNear(square, tv.drawn(square.inflate(20f)) { it == SysColor.onSurface })
        assertEquals(SysColor.onSurface, tv.colorAt(square.topLeft + Offset(20f, 20f)))
        assertEquals(Color.Black, tv.colorAt(square.topLeft + Offset(8f, 8f)))
        val code = modules()
        assertEquals(code.width, code.height)
        val screen = tv.screen()
        val finder = generateSequence(code.left) { it + 1 }.takeWhile { screen[Offset(it, code.top)] == SysColor.surface }.count()
        assertEquals(0, finder % 7, "$finder") // The mark in its corner is seven modules wide.
        val module = finder / 7
        assertEquals(0f, code.width % module)
        assertTrue(code.left - square.left >= 4 * module && square.right - code.right >= 4 * module, "$code")
        assertTrue(runCatching { tv.drawn(code) { it != SysColor.surface && it != SysColor.onSurface } }.isFailure)
    }
}
