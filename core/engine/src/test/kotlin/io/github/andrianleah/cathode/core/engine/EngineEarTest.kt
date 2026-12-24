package io.github.andrianleah.cathode.core.engine

import androidx.activity.ComponentActivity
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** It breaks when the engine keeps those it tells of a video in another place, or under another name. */
@RunWith(RobolectricTestRunner::class)
class EngineEarTest {
    private val heard = mutableListOf<MediaItemMetadata>()
    private val presenter = PlaybackPresenter.instance(Robolectric.buildActivity(ComponentActivity::class.java).setup().get())

    /** With all that the engine's own controllers ask for before the ear's turn. */
    private val metadata = fake<MediaItemMetadata>("getLiveChatKey" to null, "getCommentsKey" to null, "getTitle" to null, "getChannelId" to null)

    @Test
    fun `it hears once what the engine knows of a video, however often it joins`() {
        val ear = EngineEar(heard::add)

        ear.joinTo(presenter)
        ear.joinTo(presenter)
        presenter.onMetadata(metadata)

        assertEquals(1, heard.size)
        assertSame(metadata, heard.single())
    }

    @Test
    fun `it hears of a video before the engine opens its screen`() {
        val asked = mutableListOf<EngineVideo>()
        EngineEar(heard::add, asked::add).joinTo(presenter)
        val video = engineVideo("a")

        presenter.openVideo(video)

        assertSame(video, asked.single())
    }
}
