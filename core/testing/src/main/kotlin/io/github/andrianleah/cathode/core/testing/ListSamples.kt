package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoList.Kind
import io.github.andrianleah.cathode.core.model.VideoRow

/** The channels and lists of the approved drawings, with their videos. */
object ListSamples {
    /** Title, channel and length, by the picture's name; first, since the rows below are made of it. */
    private val known: Map<String, Triple<String, String, String>> = mapOf(
        "aurora-lake" to Triple("Northern lights over a still lake", "Polar Notes", "30:10"),
        "autumn-trail" to Triple("Riding the ridge trail before the first snow", "Two Wheels North", "24:05"),
        "autumn-trail-ridge" to Triple("Every colour of the valley from the top of the climb", "Two Wheels North", "18:31"),
        "beach-noon" to Triple("Ten hours on an empty beach", "Quiet Hours", "10:00:00"),
        "beach-noon-cam" to Triple("The bay, all day", "Quiet Hours", ""),
        "beach-noon-waves" to Triple("Three hours of small waves, seen from above", "Quiet Hours", "3:00:00"),
        "cabin-roof" to Triple("Building a cabin by hand, week twelve: the roof goes on", "Slow Timber", "31:54"),
        "cabin-roof-boards" to Triple("Week thirteen: the cabin is finished", "Slow Timber", "41:25"),
        "coast-road" to Triple("The whole coast road in one day: four hundred kilometres of cliffs", "Coastline Diaries", "38:12"),
        "coast-road-bend" to Triple("The lookout at the last bend, an hour before sunset", "Coastline Diaries", "12:46"),
        "desk-setup" to Triple("I rebuilt my desk around one monitor", "Bench Test", "11:58"),
        "harbour-dawn-boats" to Triple("The first boat out, past the lighthouse", "Harbour Cam", "42:10"),
        "harbour-dawn-lamps" to Triple("The harbour lamps come on", "Harbour Cam", "1:02:14"),
        "night-sky" to Triple("A beginner's guide to night photography", "Long Exposure", "21:37"),
        "rain-window" to Triple("Twenty minutes of rain on the window", "Quiet Hours", "20:00"),
        "rain-window-live" to Triple("Rain all night", "Quiet Hours", ""),
        "rain-window-umbrella" to Triple("Eight hours of rain on an umbrella", "Quiet Hours", "8:00:00"),
        "river-canyon" to Triple("What the river carries", "Field Notes", "19:26"),
        "river-canyon-falls" to Triple("The falls at the end of the canyon", "Field Notes", "22:13"),
        "sourdough" to Triple("Sourdough from scratch, the slow way", "Crumb Club", "16:20"),
        "sourdough-oven" to Triple("The first loaf from the new oven", "Crumb Club", "14:02"),
        "synth-studio" to Triple("Studio session: a whole track from one loop", "Room Tone", "27:48"),
    )

    /** The column of drawings 9 and 10. */
    val channels: List<VideoList> = listOf(VideoList("all", Kind.All)) +
        listOf("Field Notes", "Room Tone", "Slow Timber").map { VideoList(it, Kind.Channel, it, hasNew = true) } +
        listOf(
            "Harbour Cam", "Coastline Diaries", "Crumb Club", "Two Wheels North", "Quiet Hours", "Bench Test", "Polar Notes",
            "Long Exposure",
        ).map { VideoList(it, Kind.Channel, it) }

    /** The column of drawings 24 and 39. */
    val library: List<VideoList> = listOf(
        VideoList("history", Kind.History), VideoList("later", Kind.WatchLater), VideoList("liked", Kind.Liked),
    ) + listOf("Night skies", "Quiet evenings", "Weekend trips").map { VideoList(it, Kind.Playlist, it) }

    /** The videos of all the channels, in drawing 9: the first three are new since the last visit. */
    val all = VideoRow(
        "",
        listOf(
            video("river-canyon", "54K", "3 hours"), video("synth-studio", "310K", "10 hours"),
            video("cabin-roof-boards", "455K", "1 day"), video("harbour-dawn-lamps", "19K", "2 days"),
            video("coast-road-bend", "214K", "3 days"), video("sourdough-oven", "72K", "4 days"),
            video("autumn-trail-ridge", "88K", "5 days"), video("harbour-dawn-boats", "45K", "6 days"),
            video("river-canyon-falls", "61K", "1 week"),
        ),
    )

    /** One channel's, in drawing 10. */
    val quietHours = VideoRow(
        "",
        listOf(
            live("rain-window-live", "4.8K"), live("beach-noon-cam", "2.2K"), video("beach-noon-waves", "980K", "7 months"),
            video("rain-window-umbrella", "1.1M", "10 months"), video("rain-window", "2.4M", "1 year"),
            video("beach-noon", "5.6M", "2 years"),
        ),
    )

    /** What has been watched, in drawing 24. */
    val history = VideoRow(
        "",
        listOf(
            video("river-canyon", "54K", "3 hours", 0.5f), video("cabin-roof", "380K", "8 days", 0.7f),
            video("night-sky", "540K", "1 year", 0.35f), video("sourdough", "1.8M", "8 months", 0.7f),
            video("aurora-lake", "2.3M", "4 months", 0.55f), video("synth-studio", "310K", "10 hours", 0.9f),
            video("desk-setup", "730K", "5 months", 0.2f), video("autumn-trail", "640K", "1 month", 0.15f),
            video("coast-road", "1.2M", "2 weeks", 0.8f),
        ),
    )

    private fun video(name: String, views: String, age: String, watched: Float? = null): Video {
        val (title, channel, length) = known.getValue(name)
        return Samples.video(name, title, channel, "$views views · $age ago", Badge.Text(length), watched)
    }

    private fun live(name: String, watching: String): Video {
        val (title, channel) = known.getValue(name)
        return Samples.video(name, title, channel, "$watching watching", Badge.Live)
    }
}
