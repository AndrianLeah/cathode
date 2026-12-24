package io.github.andrianleah.cathode.core.engine

import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.Format
import com.google.android.exoplayer2.util.MimeTypes
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.ExoFormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.FormatItem
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.TrackSelectorManager
import com.liskovsoft.smartyoutubetv2.common.exoplayer.selector.track.MediaTrack
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Tracks
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class TracksTest {
    // Heights

    private fun video(width: Int, height: Int, fps: Float = 30f, codec: String = "vp9"): FormatItem =
        ExoFormatItem.from(FormatItem.TYPE_VIDEO, 0, "$width-$height-$fps", codec, width, height, fps, null, false, -1, false)

    private val wide = listOf(
        FormatItem.NO_VIDEO, video(3840, 2160, 60f), video(3840, 2160), video(2560, 1440), video(1920, 1080), video(1280, 720),
    )
    private val best = FormatItem.VIDEO_4K_VP9_60

    @Test
    fun `heights are once each, from the highest, without the one Auto plays`() {
        assertEquals(Quality(2160, listOf(1440, 1080, 720), null), quality(wide, held = best, default = best))
    }

    @Test
    fun `Auto never goes above what the device plays`() {
        val device = FormatItem.VIDEO_FHD_AVC_60

        assertEquals(Quality(1080, listOf(720), null), quality(wide, held = device, default = device))
    }

    @Test
    fun `Auto on a video with nothing that low plays its lowest`() {
        assertEquals(Quality(2160, emptyList(), null), quality(listOf(video(3840, 2160)), FormatItem.VIDEO_HD_AVC_30, FormatItem.VIDEO_HD_AVC_30))
        assertEquals(Quality(), quality(listOf(FormatItem.NO_VIDEO), best, best))
    }

    @Test
    fun `the height of an upright or a very wide picture is the one of its format`() {
        assertEquals(Quality(1080, listOf(720), null), quality(listOf(video(1080, 1920), video(720, 1280)), best, best))
        assertEquals(Quality(2160, listOf(1080), null), quality(listOf(video(3840, 1600), video(1920, 800)), best, best))
    }

    @Test
    fun `a height chosen is the highest the video has up to it`() {
        val chosen = heightPreset(1440, like = best)

        assertEquals(1440, quality(wide, held = chosen, default = best).chosen)
        assertEquals(1080, quality(wide - wide[3], held = chosen, default = best).chosen)
        // The video has nothing above: Auto plays the same.
        assertEquals(Quality(1080, listOf(720), null), quality(wide.drop(4), held = chosen, default = best))
        // Nor anything that low.
        assertEquals(1440, quality(wide.take(4), held = heightPreset(480, best), default = best).chosen)
    }

    @Test
    fun `a chosen height is asked of the engine as the device's default is, only lower`() {
        val format = heightPreset(1080, like = best).track.format

        assertEquals(listOf(1920, 1080), listOf(format.width, format.height))
        assertEquals(60f to "vp9", format.frameRate to format.codecs)
        assertEquals(null, format.id) // a kind of format to match, not one of this video's
    }

    // Languages to hear

    private fun audio(language: String?, id: String = "251", codecs: String = "opus", bitrate: Int = 128_000): FormatItem =
        ExoFormatItem.from(FormatItem.TYPE_AUDIO, 1, id, codecs, 0, 0, 0f, language, false, bitrate, false)

    @Test
    fun `languages to hear are once each, the video's own first, in the app's language`() {
        val formats = listOf(
            FormatItem.NO_AUDIO, audio("it\u2010IT (dubbed-auto)"), audio("en\u2010US (original)"),
            audio("en\u2010US (original)", "140", "mp4a.40.2"), audio("de (dubbed)"),
        )

        assertEquals(
            listOf(Track(formats[2].language, "English"), Track(formats[4].language, "German"), Track(formats[1].language, "Italian", automatic = true)),
            audioTracks(formats, playing = formats[4], Locale.ENGLISH).all,
        )
        assertEquals("German", audioTracks(formats, playing = formats[4], Locale.ENGLISH).chosen?.name)
        assertEquals(listOf("Inglese", "Italiano", "Tedesco"), audioTracks(formats, formats[4], Locale.ITALIAN).all.map { it.name })
    }

    @Test
    fun `two tracks of a language say what sets them apart`() {
        val formats = listOf(audio("es\u2010419 (dubbed)"), audio("es\u2010ES (dubbed)"), audio("en (original)"), audio("en (descriptive)"))

        assertEquals(
            listOf("English", "English (descriptive)", "Spanish (Latin America)", "Spanish (Spain)"),
            audioTracks(formats, null, Locale.ENGLISH).all.map { it.name },
        )
    }

    @Test
    fun `a video that does not name its language has no choice of it`() {
        assertEquals(Tracks(), audioTracks(listOf(FormatItem.NO_AUDIO, audio(null)), audio(null), Locale.ENGLISH))
        assertEquals(Tracks(), audioTracks(null, null, Locale.ENGLISH))
    }

    @Test
    fun `the format of a language is the one that plays now, else its best`() {
        val formats = listOf(
            FormatItem.NO_AUDIO, audio("en", "251"), audio("it", "250", bitrate = 64_000), audio("it", "251"), audio("it", "140", "mp4a.40.2", 129_000),
        )

        assertEquals(formats[3], formats.inLanguage("it", playing = formats[1]))
        assertEquals(formats[4], formats.inLanguage("it", playing = audio("en", "380")))
        assertEquals(null, formats.inLanguage("fr", playing = formats[1]))
    }

    // Languages to read

    private fun caption(name: String, roles: Int = 0): FormatItem = ExoFormatItem.from(
        MediaTrack.forRendererIndex(TrackSelectorManager.RENDERER_INDEX_SUBTITLE).apply {
            format = Format.createTextContainerFormat(
                name, null, MimeTypes.APPLICATION_TTML, MimeTypes.APPLICATION_TTML, null, -1, 0, C.ROLE_FLAG_SUBTITLE or roles, name,
            )
        },
    )

    private val own = C.ROLE_FLAG_ALTERNATE

    @Test
    fun `the automatic captions stand after the written ones of their language`() {
        val formats = listOf(
            FormatItem.SUBTITLE_NONE, caption("English", C.ROLE_FLAG_MAIN), caption("Italian"), caption("German"),
            caption("English (auto\u2010generated)*", own),
        )

        val tracks = captionTracks(formats, showing = null, Locale.ENGLISH)

        assertEquals(listOf("English" to false, "English" to true, "Italian" to false, "German" to false), tracks.all.map { it.name to it.automatic })
        assertEquals(null, tracks.chosen)
        assertEquals(tracks.all[1], captionTracks(formats, showing = formats[4].language, Locale.ENGLISH).chosen)
    }

    @Test
    fun `of the machine's translations only the one into the app's language is offered`() {
        val formats = listOf(
            caption("English (auto\u2010generated)*", own), caption("French*"), caption("German*"), caption("Italian*"), caption("Zulu*"),
        )

        assertEquals(listOf(Track(formats[3].language, "Italian", automatic = true)), captionTracks(formats, null, Locale.ITALIAN, "Italian").all.drop(1))
        assertEquals(listOf("English"), captionTracks(formats, null, Locale.ENGLISH).all.map { it.name })
    }

    @Test
    fun `of the two ways to write Chinese only Cathode's own is offered`() {
        val spoken = caption("English (auto\u2010generated)*", own)
        // With brackets as each of the two writes them.
        for ((simplified, traditional) in listOf("中文（简体）*" to "中文（繁体）*", "中文 (簡體)*" to "中文 (繁體)*")) {
            val formats = listOf(spoken, caption(simplified), caption(traditional))
            fun translated(tag: String) = captionTracks(formats, null, Locale.forLanguageTag(tag)).all.drop(1).map { it.id }

            assertEquals(listOf(formats[1].language), translated("zh-CN"))
            assertEquals(listOf(formats[2].language), translated("zh-TW"))
        }
    }

    @Test
    fun `Portuguese is one language, wherever it is written`() {
        val formats = listOf(caption("inglês (gerado automaticamente)*", own), caption("espanhol*"), caption("português*"))

        assertEquals(
            listOf("Inglês", "Português"),
            captionTracks(formats, null, Locale.forLanguageTag("pt-BR")).all.map { it.name },
        )
    }

    @Test
    fun `a language written by hand is not offered translated too`() {
        val formats = listOf(caption("Italian"), caption("English (auto\u2010generated)*", own), caption("Italian*"))

        assertEquals(listOf("Italian" to false, "English" to true), captionTracks(formats, null, Locale.ITALIAN, "Italian").all.map { it.name to it.automatic })
    }

    @Test
    fun `the translation that shows is offered whatever its language`() {
        val formats = listOf(caption("English"), caption("French*"), caption("German*"))

        val tracks = captionTracks(formats, showing = formats[2].language, Locale.ENGLISH)

        assertEquals(listOf("English", "German"), tracks.all.map { it.name })
        assertEquals("German", tracks.chosen?.name)
    }

    @Test
    fun `a language of a country keeps its name, though the player writes it small`() {
        assertEquals(
            listOf("English (United Kingdom)" to false, "Chinese (Hong Kong)" to false),
            captionTracks(listOf(caption("English (United Kingdom)"), caption("Chinese (Hong Kong)")), null, Locale.ENGLISH)
                .all.map { it.name to it.automatic },
        )
    }

    @Test
    fun `a video without captions has none`() {
        assertEquals(Tracks(), captionTracks(listOf(FormatItem.SUBTITLE_NONE), null, Locale.ENGLISH))
        assertEquals(Tracks(), captionTracks(null, null, Locale.ENGLISH))
    }
}
