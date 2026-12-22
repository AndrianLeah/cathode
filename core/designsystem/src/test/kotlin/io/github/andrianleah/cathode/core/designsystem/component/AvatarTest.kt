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
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.along
import io.github.andrianleah.cathode.core.testing.assertNear
import io.github.andrianleah.cathode.core.testing.get
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An avatar of 192 px at 200, 200, in px of the drawings. */
@RunWith(RobolectricTestRunner::class)
class AvatarTest {
    @get:Rule val tv = TvRule()

    private val place = Rect(200f, 200f, 392f, 392f)
    private var name by mutableStateOf("Maya")
    private var picture by mutableStateOf<String?>(null)
    private var shape by mutableStateOf(AvatarShape.Circle)

    private fun show() = tv.show {
        CathodeTheme {
            Box(Modifier.offset(100.dp, 100.dp)) { Avatar(name, picture, Size.avatarPage, Modifier.testTag("avatar"), shape) }
        }
    }

    private fun isMayas(color: Color) = color == avatarColor("Maya")

    @Test
    fun `its letter is the first of the name, in capitals`() {
        val letters = mapOf("maya" to "M", "  émile" to "É", "🌌 Sky" to "S", "مرحبا" to "م", "42 things" to "4", "🌌" to "", "" to "")
        letters.forEach { (name, letter) -> assertEquals(letter, initialOf(name), name) }
    }

    @Test
    fun `a name always has the same colour, and names have all six`() {
        assertEquals(avatarColor("Maya"), avatarColor(" Maya "))
        assertEquals(6, (1..60).map { avatarColor("Channel $it") }.toSet().size)
    }

    @Test
    fun `without a picture it is the letter on the name's colour, whatever the name`() {
        show()
        assertNear(place, tv.drawn(place.inflate(20f), ::isMayas))
        tv.drawn(place) { it == SysColor.onSurface }

        name = ""
        assertNear(place, tv.drawn(place.inflate(20f)) { it == avatarColor("") })
        listOf("🌌 Sky", "مرحبا", "W").forEach {
            name = it
            assertNear(place, tv.drawn(place.inflate(20f)) { color -> color == avatarColor(it) })
            val letter = tv.bounds("initial")
            assertTrue(letter.left >= place.left && letter.right <= place.right && letter.top >= place.top && letter.bottom <= place.bottom, it)
        }
    }

    @Test
    fun `it is a circle, a square or a cookie with a lobe on top`() {
        show()
        val corner = place.topLeft + Offset(20f, 20f) // In the square's round corner, out of the circle.
        val between = place.along(20f, 0.96f) // Between two lobes of nine.
        assertEquals(Color.Black, tv.colorAt(corner))
        assertTrue(isMayas(tv.colorAt(between)))

        shape = AvatarShape.Square
        assertTrue(isMayas(tv.colorAt(corner)))
        assertEquals(Color.Black, tv.colorAt(place.topLeft + Offset(8f, 8f)))

        shape = AvatarShape.Cookie
        assertEquals(Color.Black, tv.colorAt(between))
        val screen = tv.screen()
        repeat(9) { assertTrue(isMayas(screen[place.along(40f * it, 0.96f)]), "lobe $it") }
    }

    @Test
    fun `its picture covers the letter once it is there`() {
        picture = "file:///nowhere.webp"
        show()
        assertTrue(isMayas(tv.colorAt(place.along(90f, 0.9f))))

        picture = Samples.home[0].videos[1].pictureUrl // The loaf, on yellow.
        tv.compose.waitUntil(5_000) { !isMayas(tv.colorAt(place.along(90f, 0.9f))) }
        val left = runCatching { tv.drawn(place, ::isMayas) }.getOrNull()
        assertTrue(left == null || left.width < 2f, "$left")
        assertEquals(Color.Black, tv.colorAt(place.topLeft + Offset(20f, 20f)))
    }
}
