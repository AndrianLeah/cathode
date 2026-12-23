package io.github.andrianleah.cathode.core.engine

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.Video
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class CardMappingTest {
    @Test
    fun `what is found with a video's id is a video, though the engine gives it no type`() {
        val video = assertIs<Video>(foundItem("A cabin", "Slow Timber • 380K views • 4 days ago", videoId = "v", badge = "33:26").toCard())

        assertEquals("v", video.id)
        assertEquals("Slow Timber" to "380K views · 4 days ago", video.channel to video.details)
    }

    @Test
    fun `a video that names its channel's id is still a video`() {
        assertIs<Video>(foundItem("A cabin", "Slow Timber", videoId = "v", channel = "UCslow").toCard())
    }

    @Test
    fun `a channel's id alone is a channel, with its subscribers and without its handle`() {
        assertEquals(
            Channel("UCslow", "Slow Timber", "412K subscribers", "picture"),
            foundItem("Slow Timber", "@slowtimber • 412K subscribers", channel = "UCslow").toCard(),
        )
    }

    @Test
    fun `a channel may keep its subscribers to itself`() {
        assertEquals("", assertIs<Channel>(foundItem("Slow Timber", "@slowtimber", channel = "UCslow").toCard()).subscribers)
        assertEquals("", assertIs<Channel>(foundItem("Slow Timber", null, channel = "UCslow").toCard()).subscribers)
    }

    @Test
    fun `a playlist's id is a playlist, with whose it is and how many videos`() {
        assertEquals(
            Playlist("VLPLweeks", "Every week", "Slow Timber", "17 videos", "picture"),
            foundItem("Every week", "Slow Timber", channel = "VLPLweeks", badge = "17 videos").toCard(),
        )
        assertNull(assertIs<Playlist>(foundItem("Every week", "Slow Timber", channel = "VLPLweeks").toCard()).count)
    }

    @Test
    fun `an album says how many songs it has in its second title`() {
        val album = assertIs<Playlist>(foundItem("Late sessions", "Room Tone • Album • 21 songs", channel = "VLOLlate").toCard())

        assertEquals("Room Tone" to "21 songs", album.by to album.count)
    }

    @Test
    fun `a Short, a post and what has no name are no cards`() {
        assertNull(foundItem("A short", "Slow Timber", videoId = "v", shorts = true).toCard())
        assertNull(foundItem(null, null).toCard())
        assertNull(foundItem("", "412K subscribers", channel = "UCslow").toCard())
        assertNull(foundItem(null, "Slow Timber", channel = "VLPLweeks").toCard())
        assertNull(foundItem("Movies", null, channel = "FEmovies").toCard())
    }

    // On a channel's page

    private val page = Channel("UCslow", "Slow Timber", "412K subscribers", null)
    private fun there(second: String?, live: Boolean = false): Pair<String, String> {
        val video = assertIs<Video>(item("v", second = second, author = "4K", live = live).toCard(page))
        return video.channel to video.details
    }

    @Test
    fun `a video there is the channel's, whose name the service leaves out`() {
        assertEquals("Slow Timber" to "371K views · 1 month ago", there("371K views • 1 month ago"))
        assertEquals("Slow Timber" to "99 watching", there("99 watching", live = true))
        assertEquals("Slow Timber" to "", there(null))
    }

    @Test
    fun `a video of others there names them`() {
        assertEquals("Quiet Hours" to "177K views · 7 days ago", there("Quiet Hours • 177K views • 7 days ago"))
        assertEquals("Quiet Hours" to "43 watching", there("Quiet Hours • 43 watching", live = true))
    }

    @Test
    fun `a video there may have the channel's name and nothing else`() {
        assertEquals("Slow Timber" to "", there("Slow Timber • @slowtimber", live = true))
        assertEquals("Slow Timber" to "2 days ago", there("Slow Timber • 2 days ago"))
    }

    @Test
    fun `a playlist there is the channel's, but for an album`() {
        val weeks = item(null, "Weeks", "4.7K views", badge = "13 videos", channel = "VLPLweeks", type = MediaItem.TYPE_PLAYLIST)
        assertEquals(Playlist("VLPLweeks", "Weeks", "Slow Timber", "13 videos", null), weeks.toCard(page))

        val album = item(null, "Late sessions", "Room Tone • Album • 21 songs", channel = "VLOLlate", type = MediaItem.TYPE_PLAYLIST)
        assertEquals(Playlist("VLOLlate", "Late sessions", "Room Tone", "21 songs", null), album.toCard(page))
    }

    @Test
    fun `the channel itself is no card on its own page`() {
        assertNull(item(null, "Videos", null, channel = "UCslow", type = MediaItem.TYPE_CHANNEL).toCard(page))
    }
}
