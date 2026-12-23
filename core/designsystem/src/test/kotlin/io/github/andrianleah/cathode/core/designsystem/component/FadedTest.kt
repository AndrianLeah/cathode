package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FadedTest {
    @get:Rule val tv = TvRule()

    @Test
    fun `each thing fades by itself, straight onto the screen, and not a picture of them all`() {
        tv.show {
            Box(Modifier.faded({ 0.5f })) {
                Box(Modifier.size(100.dp).background(Color.White))
                Box(Modifier.size(50.dp).background(Color.White))
            }
        }
        assertEquals(0.5f, tv.colorAt(Offset(150f, 150f)).red, 0.01f)
        assertEquals(0.75f, tv.colorAt(Offset(50f, 50f)).red, 0.01f) // Where the two overlap, each is seen through the other.
    }

    @Test
    fun `what fades in something that fades is fainter still`() {
        tv.show { Box(Modifier.faded({ 0.5f })) { Box(Modifier.faded({ 0.5f }).size(100.dp).background(Color.White)) } }
        assertEquals(0.25f, tv.colorAt(Offset(50f, 50f)).red, 0.01f)
    }

    @Test
    fun `a spring that runs past its ends fades no further than all or nothing`() {
        tv.show {
            Box(Modifier.faded({ 1.1f }).size(100.dp).background(Color.White))
            Box(Modifier.faded({ -0.1f }).size(50.dp).background(Color.Red))
        }
        assertEquals(Color.White, tv.colorAt(Offset(50f, 50f)))
    }
}
