package io.github.andrianleah.cathode.core.designsystem.picture

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.IOException
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class CardPictureTest {
    @get:Rule val tv = TvRule()

    private val picture = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
    private var online = false
    private var asked = 0

    /** Whether the picture, all red, is on the screen. */
    private val shown get() = runCatching { tv.drawn(Rect(0f, 0f, 320f, 180f)) { it.red == 1f && it.green == 0f } }.isSuccess

    @OptIn(DelicateCoilApi::class)
    private fun show(address: String?) {
        val network = Interceptor { chain ->
            asked++
            if (online) SuccessResult(picture.asImage(), chain.request, DataSource.NETWORK)
            else ErrorResult(null, chain.request, IOException("No connection"))
        }
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(RuntimeEnvironment.getApplication())
                .coroutineContext(Dispatchers.Unconfined).components { add(network) }.build(),
        )
        tv.show { CardPicture(address, Modifier.size(160.dp, 90.dp)) }
    }

    private fun wait(seconds: Int) {
        tv.compose.mainClock.advanceTimeBy(seconds * 1_000L)
        tv.compose.waitForIdle()
    }

    @Test
    fun `a picture that could not be loaded comes once it can be`() {
        show("https://pictures/1")
        wait(seconds = 60)
        assertEquals(false, shown)

        online = true
        wait(seconds = 20)

        assertEquals(true, shown)
        val enough = asked
        wait(seconds = 60)
        assertEquals(enough, asked)
    }

    @Test
    fun `meanwhile it is asked for less and less often`() {
        show("https://pictures/1")
        assertEquals(1, asked)
        wait(seconds = 3)
        assertEquals(2, asked)
        wait(seconds = 60)
        assertEquals(7, asked)
    }

    @Test
    fun `a video without a picture asks for none`() {
        show(null)
        wait(seconds = 60)
        assertEquals(false, shown)
        assertEquals(true, asked <= 1)
    }
}
