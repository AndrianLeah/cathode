package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.PlaylistPlace
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow

/** The channel and the playlist of drawing 23 and drafts 11 to 13 of Search and channels. */
object ChannelSamples {
    val quietHours = Channel("quiet hours", "Quiet Hours", "412K subscribers", null)

    private fun long(name: String, title: String, length: String, details: String, channel: String = "Quiet Hours") =
        Samples.video(name, title, channel, details, Badge.Text(length))

    private val beach = long("beach-noon", "Ten hours on an empty beach", "10:00:00", "5.6M views · 2 years ago")
    private val waves = long("beach-noon-waves", "Three hours of small waves, seen from above", "3:00:00", "980K views · 7 months ago")

    /** Drawing 23's rows. */
    val videos: List<CardRow<Card>> = listOf(
        CardRow(
            "Videos",
            listOf(
                beach,
                long("rain-window", "Twenty minutes of rain on the window", "20:00", "2.4M views · 1 year ago"),
                long("rain-window-umbrella", "Eight hours of rain on an umbrella", "8:00:00", "1.1M views · 10 months ago"),
                waves,
            ),
        ),
        CardRow(
            "Live",
            listOf(
                Samples.video("rain-window-live", "Rain all night", "Quiet Hours", "4.8K watching", Badge.Live),
                Samples.video("beach-noon-cam", "The bay, all day", "Quiet Hours", "2.2K watching", Badge.Live),
            ),
        ),
    )

    private fun playlist(picture: String, title: String, count: String) =
        Playlist(picture, title, "Quiet Hours", "$count videos", Samples.pictureUrl(picture))

    /** What draft 12 finds further down that page. */
    val others: List<CardRow<Card>> = listOf(
        CardRow(
            "Playlists",
            listOf(
                playlist("beach-noon", "The sea, without a word", "11"),
                playlist("rain-window", "Rain, for every kind of night", "24"),
                playlist("night-sky", "Fall asleep under the stars", "9"),
                playlist("harbour-dawn-boats", "Early mornings", "6"),
            ),
        ),
        CardRow(
            "Other channels",
            listOf(
                Channel("room tone", "Room Tone", "96K subscribers", null),
                Channel("long exposure", "Long Exposure", "1.2M subscribers", null),
                Channel("harbour cam", "Harbour Cam", "58K subscribers", null),
                Channel("polar notes", "Polar Notes", "740K subscribers", null),
            ),
        ),
    )

    /** Draft 13's playlist, and its videos. */
    val sea = Playlist("sea", "The sea, without a word", "Quiet Hours", "11 videos", null)
    val seaVideos: VideoRow = VideoRow(
        "",
        listOf(
            beach,
            waves,
            long("harbour-dawn-boats", "The first boat out, past the lighthouse", "42:10", "45K views · 6 days ago", "Harbour Cam"),
            long("coast-road-bend", "The lookout at the last bend, an hour before sunset", "12:46", "214K views · 3 days ago", "Coastline Diaries"),
        ).mapIndexed { index, video: Video -> video.copy(place = PlaylistPlace(sea.id, index)) },
    )
}
