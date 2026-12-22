package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SAID = "Nine nights of cloud, and then this."

@RunWith(RobolectricTestRunner::class)
class CaptionBoxTest {
    @get:Rule val tv = TvRule()

    private fun show(vararg texts: String) = tv.show {
        CathodeTheme {
            Column(
                Modifier.fillMaxSize().background(Color.Blue), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
            ) { texts.forEach { CaptionBox(it, Type.caption, Modifier.testTag(it)) } }
        }
    }

    @Test
    fun `it stands around its words`() {
        show(SAID)

        val box = tv.bounds(SAID)
        assertEquals(84f, box.height)
        assertEquals(831f + 48f, box.width, 6f)
        assertEquals(960f, box.center.x, 1f)
        val ink = tv.drawn(box) { it.red > 0.9f }
        assertEquals(box.center.x, ink.center.x, 3f)
        assertTrue(ink.left - box.left in 24f..32f, "$ink in $box")
        tv.compose.onNodeWithText(SAID).assertExists()
    }

    @Test
    fun `it is as wide as its longest line`() {
        val twoLines = "🌌 one\ntwo and a little more"
        show(twoLines, "two and a little more", "$SAID $SAID")

        assertEquals(152f, tv.bounds(twoLines).height)
        assertEquals(tv.bounds("two and a little more").width, tv.bounds(twoLines).width, 2f)
        val wrapped = tv.bounds("$SAID $SAID")
        assertEquals(152f, wrapped.height)
        assertTrue(wrapped.width < 1344f, "$wrapped")
    }

    @Test
    fun `nothing leaves it, in any script`() {
        val texts = listOf("مرحبا بالعالم", "ชื่อวิดีโอภาษาไทย", "m".repeat(400))
        show(*texts.toTypedArray())

        texts.forEach { text ->
            val box = tv.bounds(text)
            assertTrue(box.width <= 1344f && box.height <= 220f, "$text: $box")
            val around = Rect(0f, box.top, 1920f, box.bottom)
            val ink = tv.drawn(around) { it.red > 0.5f }
            assertTrue(ink.left >= box.left && ink.right <= box.right, "$text: $ink in $box")
        }
    }

    @Test
    fun `without words there is no box`() {
        tv.show { CathodeTheme { Box(Modifier.testTag("around")) { CaptionBox("", Type.caption) } } }

        assertEquals(0f, tv.bounds("around").height)
    }
}
