package io.github.andrianleah.cathode.core.engine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.Format
import com.google.android.exoplayer2.RendererCapabilities
import com.google.android.exoplayer2.Timeline
import com.google.android.exoplayer2.source.MediaSource.MediaPeriodId
import com.google.android.exoplayer2.source.TrackGroup
import com.google.android.exoplayer2.source.TrackGroupArray
import com.google.android.exoplayer2.trackselection.AdaptiveTrackSelection
import com.google.android.exoplayer2.util.MimeTypes
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.listener.PlayerEventListener
import com.liskovsoft.smartyoutubetv2.common.exoplayer.controller.ExoPlayerController
import com.liskovsoft.smartyoutubetv2.common.exoplayer.versions.selector.RestoreTrackSelector
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val AUTOMATIC = "English (auto\u2010generated)*"

/** The choices over the engine's own controller, track selector and settings; only the player itself is not there. */
@RunWith(RobolectricTestRunner::class)
class TrackChoicesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val kept = PlayerData.instance(context)
    private val controller = ExoPlayerController(context, idle<PlayerEventListener>())
    private val selector = RestoreTrackSelector(AdaptiveTrackSelection.Factory())
    private val channels = ChannelChoices(context)
    private var language = Locale.ENGLISH
    private val tracks = TrackChoices(context, controller, channels) { language }.also { it.selector = selector }

    /** Held here: the controller does not. */
    private var video: EngineVideo? = null

    @BeforeTest
    fun `a video with captions plays`() {
        selector.init({}, fake())
        controller.setTrackSelector(selector)
        while (kept.isSubtitlesPerChannelEnabled("lake")) kept.disableSubtitlesPerChannel("lake")
        kept.setSpeed("lake", 1f)
        play(engineVideo("a") { channelId = "lake" })
        load("English", "Italian", AUTOMATIC)
    }

    private fun play(video: EngineVideo) {
        this.video = video
        controller.video = video
    }

    /** What ExoPlayer does once it knows the media's tracks. */
    private fun load(vararg captions: String) {
        val renderers = listOf(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_AUDIO, C.TRACK_TYPE_TEXT).map { type ->
            object : RendererCapabilities {
                override fun getTrackType() = type
                override fun supportsFormat(format: Format) =
                    if (MimeTypes.getTrackType(format.sampleMimeType) == type) RendererCapabilities.FORMAT_HANDLED else 0
                override fun supportsMixedMimeTypeAdaptation() = 0
            }
        }
        val groups = captions.map {
            val own = if (it == AUTOMATIC) C.ROLE_FLAG_ALTERNATE else 0
            val mime = MimeTypes.APPLICATION_TTML
            TrackGroup(Format.createTextContainerFormat(it, null, mime, mime, null, -1, 0, C.ROLE_FLAG_SUBTITLE or own, it))
        }
        val result = selector.selectTracks(
            renderers.toTypedArray(), TrackGroupArray(*groups.toTypedArray()), MediaPeriodId(Any()), Timeline.EMPTY,
        )
        selector.onSelectionActivated(result.info)
    }

    private fun choose(name: String, automatic: Boolean = false) =
        tracks.setCaptions(tracks.captions.all.first { it.name == name && it.automatic == automatic })

    private fun chosen() = tracks.captions.chosen?.let { it.name to it.automatic }

    @Test
    fun `the captions chosen are the ones that show, though the engine takes others for the same`() {
        assertEquals(null, chosen())
        choose("English")
        assertEquals("English" to false, chosen())
        choose("English", automatic = true)
        assertEquals("English" to true, chosen())
        choose("Italian")
        assertEquals("Italian" to false, chosen())
        tracks.setCaptions(null)
        assertEquals(null, chosen())
    }

    @Test
    fun `captions turned off stay off for the channel, however often they were chosen`() {
        choose("English")
        choose("Italian")
        choose("English", automatic = true)
        assertEquals(true, kept.isSubtitlesPerChannelEnabled("lake"))

        tracks.setCaptions(null)

        assertEquals(false, kept.isSubtitlesPerChannelEnabled("lake"))
    }

    @Test
    fun `what is chosen before the engine knows the channel is kept once it does`() {
        val opened = engineVideo("b")
        play(opened)
        choose("Italian")
        channels.setSpeed(opened, 1.25f)
        channels.setSpeed(opened, 1.5f)
        channels.onVideo(opened)
        assertEquals(false, kept.isSubtitlesPerChannelEnabled("lake"))

        opened.channelId = "lake"
        channels.onVideo(opened)

        assertEquals(true, kept.isSubtitlesPerChannelEnabled("lake"))
        assertEquals("italian", kept.lastSubtitleFormat.language)
        assertEquals(1.5f, kept.getSpeed("lake"))
    }

    @Test
    fun `captions turned off before the engine knows the channel stay off`() {
        choose("English")
        val opened = engineVideo("b")
        play(opened)
        tracks.setCaptions(null)

        opened.channelId = "lake"
        channels.onVideo(opened)

        assertEquals(false, kept.isSubtitlesPerChannelEnabled("lake"))
    }

    @Test
    fun `what waited for one video's channel is not the next one's`() {
        play(engineVideo("b"))
        choose("Italian")
        channels.setSpeed(video, 2f)

        channels.onVideo(engineVideo("c") { channelId = "lake" })

        assertEquals(false, kept.isSubtitlesPerChannelEnabled("lake"))
        assertEquals(1f, kept.getSpeed("lake"))
    }
}
