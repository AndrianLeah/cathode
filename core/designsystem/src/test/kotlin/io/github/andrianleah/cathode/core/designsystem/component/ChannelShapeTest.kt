package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ChannelShapeTest {
    @get:Rule val tv = TvRule()

    private val ids = List(200) { "channel $it" }

    @Test
    fun `a channel always has the same shape, and all of them are used about as much`() {
        ids.forEach { assertSame(channelShape(it), channelShape(it)) }
        val times = ids.groupingBy(::channelShape).eachCount()
        assertEquals(5, times.size)
        assertTrue(times.values.all { it > 20 }, "${times.values}")
    }

    @Test
    fun `however far it has turned, it fills its square and does not leave it`() {
        val square = Rect(200f, 200f, 500f, 500f)
        var shape by mutableStateOf(channelShape("any"))
        var turned by mutableFloatStateOf(0f)
        tv.show {
            Box(Modifier.offset(100.dp, 100.dp).size(150.dp).cutTo(shape) { turned }.background(Color.White))
        }
        ids.map(::channelShape).distinct().forEach { one ->
            shape = one
            listOf(0f, 0.25f, 0.5f, 0.8f, 1f).forEach { part ->
                turned = part
                tv.compose.waitForIdle()
                val drawn = tv.drawn(square.inflate(60f)) { it.red > 0.5f }
                val sides = listOf(drawn.left - square.left, drawn.top - square.top, square.right - drawn.right, square.bottom - drawn.bottom)
                assertTrue(sides.all { it > -1f }, "out of it at $part: $sides")
                assertTrue(sides.any { it < 1.5f } && sides.all { it < 20f }, "small at $part: $sides")
                if (part == 0f) assertTrue(abs(drawn.center.x - square.center.x) < 1.5f, "aside: $sides")
            }
        }
    }
}
