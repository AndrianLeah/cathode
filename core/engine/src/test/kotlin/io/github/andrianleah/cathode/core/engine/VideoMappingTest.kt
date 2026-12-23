package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.PlaylistPlace
import io.github.andrianleah.cathode.core.model.Video
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The texts are shaped as the engine sent them on 2026-12-22, signed out. */
class VideoMappingTest {
    private fun map(item: MediaItem): Video = item.toVideo()!!

    @Test
    fun `a video's second title is its channel, then its details`() {
        val video = map(item("a", second = "Polar Notes • 2.3M views • 4 months ago", badge = "30:10", percent = 55))

        assertEquals("Polar Notes", video.channel)
        assertEquals("2.3M views · 4 months ago", video.details)
        assertEquals(Badge.Text("30:10"), video.badge)
        assertEquals(0.55f, video.watched)
    }

    @Test
    fun `a series names its channel after the episode`() {
        val video = map(item("a", second = "The roof goes on • Slow Timber", author = "Slow Timber • @slowtimber"))

        assertEquals("Slow Timber" to "The roof goes on", video.channel to video.details)
    }

    @Test
    fun `an author the second title does not name is not the channel`() {
        val video = map(item("a", second = "Polar Notes • 1 view", author = "Somebody else • @else"))

        assertEquals("Polar Notes" to "1 view", video.channel to video.details)
    }

    @Test
    fun `a live stream says so and shows no progress`() {
        val video = map(item("a", second = "Harbour Cam", badge = "LIVE", live = true, percent = 0))

        assertEquals(Triple(Badge.Live, "", null), Triple(video.badge, video.details, video.watched))
        assertNull(map(item("a", live = true, percent = 40)).watched)
    }

    @Test
    fun `a video never watched, or watched to the end, has a progress the bar can draw`() {
        assertNull(map(item("a", percent = -1)).watched)
        assertNull(map(item("a", percent = 0)).watched)
        assertEquals(1f, map(item("a", percent = 100)).watched)
        assertEquals(1f, map(item("a", percent = 130)).watched)
    }

    @Test
    fun `marks of text direction are dropped`() {
        assertEquals("Polar Notes", map(item("a", second = "\u2068Polar Notes\u2069 • 1 view")).channel)
    }

    @Test
    fun `a wide gap parts them too, as the service sometimes sends it, and a space in a number does not`() {
        val video = map(item("a", second = "Polar Notes  \u00A0  2\u00A0300 watching  \u00A0  3 min ago"))

        assertEquals("Polar Notes", video.channel)
        assertEquals("2\u00A0300 watching · 3 min ago", video.details)
    }

    @Test
    fun `empty parts of the second title are dropped`() {
        val video = map(item("a", second = " • Polar Notes •  • 1 view • "))

        assertEquals("Polar Notes" to "1 view", video.channel to video.details)
    }

    @Test
    fun `a video with no texts still maps`() {
        assertEquals(Video("a", "", "", "", null, null, null), map(item("a", title = null, second = null, picture = null)))
        assertEquals(Video("a", "", "", "", null, null, null), map(item("a", title = "", second = "", badge = " ", picture = "")))
    }

    @Test
    fun `the picture is the card's`() {
        assertEquals("https://example.org/a.jpg", map(item("a", picture = "https://example.org/a.jpg")).pictureUrl)
    }

    @Test
    fun `shorts, channels and items without an id are not videos`() {
        assertNull(item("s", shorts = true).toVideo())
        assertNull(item("c", type = MediaItem.TYPE_CHANNEL).toVideo())
        assertNull(item("u", type = MediaItem.TYPE_UNDEFINED).toVideo())
        assertNull(item(null).toVideo())
        assertNull(item(" ").toVideo())
    }

    @Test
    fun `a video of a playlist knows its place there, and the engine gets it back`() {
        val video = item("a", playlist = "PL1", index = 3).toVideo()!!
        assertEquals(PlaylistPlace("PL1", 3), video.place)
        assertEquals("PL1" to 3, video.toEngine().run { playlistId to playlistIndex })

        val alone = item("b").toVideo()!!
        assertNull(alone.place)
        assertEquals(null to -1, alone.toEngine().run { playlistId to playlistIndex })
    }
}
