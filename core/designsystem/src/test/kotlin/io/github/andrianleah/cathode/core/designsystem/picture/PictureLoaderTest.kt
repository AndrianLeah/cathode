package io.github.andrianleah.cathode.core.designsystem.picture

import android.graphics.Bitmap
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.ImageRequest
import coil3.request.allowHardware
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import okio.Buffer
import okio.ForwardingSource
import okio.buffer
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class PictureLoaderTest {
    @get:Rule val tv = TvRule()

    private val context = RuntimeEnvironment.getApplication()
    private val png = ByteArrayOutputStream()
        .also { Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    /** The loader the app draws with. */
    @OptIn(DelicateCoilApi::class)
    private fun loader(): ImageLoader {
        SingletonImageLoader.reset()
        tv.show { CathodeTheme {} }
        return tv.compose.runOnIdle { SingletonImageLoader.get(context) }
    }

    /** A picture that takes a while to read, by its number: they are all different. */
    private data class Sample(val number: Int)

    private val open = AtomicInteger()
    private val mostOpen = AtomicInteger()
    private val hardware = AtomicInteger()
    private val slow = Fetcher.Factory<Sample> { _, options, _ ->
        if (options.allowHardware) hardware.incrementAndGet()
        Fetcher { SourceFetchResult(ImageSource(SlowSource().buffer(), options.fileSystem), "image/png", DataSource.NETWORK) }
    }

    private inner class SlowSource : ForwardingSource(Buffer().write(png)) {
        private var isOpen = false

        override fun read(sink: Buffer, byteCount: Long): Long {
            if (!isOpen) mostOpen.accumulateAndGet(open.incrementAndGet(), ::maxOf)
            isOpen = true
            Thread.sleep(20)
            return super.read(sink, byteCount)
        }

        override fun close() {
            if (isOpen) open.decrementAndGet()
            isOpen = false
            super.close()
        }
    }

    @Test
    fun `pictures that come together are read one at a time, into memory the drawing takes them from when it has time`() {
        val loader = loader()
        runBlocking {
            List(6) { async { loader.execute(ImageRequest.Builder(context).data(Sample(it)).fetcherFactory(slow).build()) } }
                .awaitAll().forEach { assertEquals(320, it.image?.width, "$it") }
        }
        assertEquals(1, mostOpen.get())
        assertEquals(0, hardware.get())
    }
}
