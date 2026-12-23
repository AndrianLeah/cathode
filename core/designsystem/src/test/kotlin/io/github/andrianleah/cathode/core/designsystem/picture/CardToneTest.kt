package io.github.andrianleah.cathode.core.designsystem.picture

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okio.buffer
import okio.source
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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

    @OptIn(DelicateCoilApi::class)
    @Test
    fun `a picture on the screen is not read again for its tone`() {
        var read = 0
        val pictures = Fetcher.Factory<Uri> { _, options, _ ->
            Fetcher {
                read++
                SourceFetchResult(ImageSource(Samples.picture("sourdough").source().buffer(), options.fileSystem), null, DataSource.NETWORK)
            }
        }
        SingletonImageLoader.setUnsafe(
            pictureLoader(RuntimeEnvironment.getApplication()).newBuilder()
                .coroutineContext(Dispatchers.Unconfined).components { add(pictures) }.build(),
        )
        lateinit var tone: State<Color>
        tv.show {
            CardPicture("https://pictures/on-the-screen", Modifier.size(Size.cardWidthFocused, Size.cardThumbnailFocused))
            tone = rememberCardTone("https://pictures/on-the-screen")
        }
        tv.compose.waitUntil(10_000) { tone.value == cardTone(Color(0xFFF8C010)) }
        assertEquals(1, read)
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
