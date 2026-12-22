package io.github.andrianleah.cathode.core.designsystem.picture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class CardToneTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `only a card that keeps the focus has its colour measured`() {
        val measured = mutableListOf<String>()
        var focused by mutableStateOf("passed 1")
        tv.compose.mainClock.autoAdvance = false
        tv.show { key(focused) { rememberCardTone(focused) { address -> measured += address; Color.Red } } }

        listOf("passed 2", "passed 3", "kept").forEach {
            tv.compose.mainClock.advanceTimeBy(100) // A held key passes one in half of this.
            tv.compose.runOnIdle { focused = it }
            tv.compose.waitForIdle() // The page hears of it now, not at the end of the next wait.
        }
        tv.compose.mainClock.advanceTimeBy(1_000)

        assertEquals(listOf("kept"), measured)
    }

    @Test
    fun `the tone is the drawings' rule`() {
        // docs/design-system.md, cathode.color.card-tone: sourdough, cabin-roof, synth-studio.
        assertEquals(0xFF2E2712.toInt(), cardTone(Color(0xFFF8C010)).toArgb())
        assertEquals(0xFF132029.toInt(), cardTone(Color(0xFF1888D0)).toArgb())
        assertEquals(0xFF181117.toInt(), cardTone(Color(0xFF400838)).toArgb())
    }

    @Test
    fun `a picture's colour is the one measured for the drawings`() = runTest {
        val measured = mapOf("sourdough" to 0xFFF8C010, "cabin-roof" to 0xFF1888D0, "synth-studio" to 0xFF400838)
        measured.forEach { (name, colour) ->
            val picture = BitmapFactory.decodeFile(Samples.picture(name).path)
            val asShown = Bitmap.createScaledBitmap(picture, 584, 329, true)
            assertEquals(Color(colour), dominantColor(asShown), name)
        }
    }

    @Test
    fun `a picture of one flat black has no colour`() = runTest {
        assertEquals(null, dominantColor(Bitmap.createBitmap(584, 329, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF000000.toInt()) }))
    }
}
