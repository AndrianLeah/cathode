package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoRow
import java.io.File

/** The videos of the approved drawings, with their pictures from `design/video-pictures/`. */
object Samples {
    private val root = generateSequence(File("").absoluteFile, File::getParentFile).first { File(it, "settings.gradle.kts").exists() }

    /** The file of a sample video's picture, as its cards draw it (584 wide). */
    fun picture(name: String) = File(root, "design/video-pictures/$name-card.webp")

    /** The same picture as large as the screen, as the video that plays. */
    fun wholePicture(name: String) = File(root, "design/video-pictures/$name.webp")

    internal fun pictureUrl(name: String) = picture(name).toURI().toString()

    internal fun video(name: String, title: String, channel: String, details: String, badge: Badge, watched: Float? = null) =
        Video(name, title, channel, details, badge, watched, pictureUrl(name))

    private fun live(name: String, title: String, channel: String, watching: String) =
        video(name, title, channel, "$watching watching", Badge.Live)

    /** Drawing 01's rows. */
    val home: List<VideoRow> = listOf(
        VideoRow(
            "Continue watching",
            listOf(
                video("night-sky", "A beginner's guide to night photography", "Long Exposure", "540K views · 1 year ago", Badge.Text("21:37"), 0.35f),
                video("sourdough", "Sourdough from scratch, the slow way", "Crumb Club", "1.8M views · 8 months ago", Badge.Text("16:20"), 0.7f),
                video("aurora-lake", "Northern lights over a still lake", "Polar Notes", "2.3M views · 4 months ago", Badge.Text("30:10"), 0.55f),
                video("desk-setup", "I rebuilt my desk around one monitor", "Bench Test", "730K views · 5 months ago", Badge.Text("11:58"), 0.2f),
            ),
        ),
        VideoRow(
            "New from your subscriptions",
            listOf(
                video("river-canyon", "What the river carries", "Field Notes", "54K views · 3 hours ago", Badge.Text("19:26")),
                video("synth-studio", "Studio session: a whole track from one loop", "Room Tone", "310K views · 10 hours ago", Badge.Text("27:48")),
                video("cabin-roof-boards", "Week thirteen: the cabin is finished", "Slow Timber", "455K views · 1 day ago", Badge.Text("41:25")),
                video("harbour-dawn-lamps", "The harbour lamps come on", "Harbour Cam", "19K views · 2 days ago", Badge.Text("1:02:14")),
            ),
        ),
    )

    /** Drawing 04's rows; made only when asked for, since the lists they pick from are themselves made with what is here. */
    val compactHome: List<VideoRow> by lazy {
        fun VideoRow.pick(vararg names: String) = names.map { name -> cards.first { it.id == name } }
        listOf(
            VideoRow(
                "Continue watching",
                ListSamples.history.pick("night-sky", "river-canyon", "aurora-lake", "desk-setup", "autumn-trail"),
            ),
            VideoRow(
                "New from your subscriptions",
                ListSamples.all.pick("synth-studio", "cabin-roof-boards", "harbour-dawn-lamps", "coast-road-bend", "sourdough-oven"),
            ),
        )
    }

    /** Drawing 25's rows. */
    val live: List<VideoRow> = listOf(
        VideoRow(
            "Popular now",
            listOf(
                live("rain-window-live", "Rain all night", "Quiet Hours", "4.8K"),
                live("night-sky-meteors", "Meteor shower, all night", "Long Exposure", "3.4K"),
                live("beach-noon-cam", "The bay, all day", "Quiet Hours", "2.2K"),
                live("harbour-dawn", "The harbour at dawn", "Harbour Cam", "1.1K"),
            ),
        ),
        VideoRow(
            "Recommended",
            listOf(
                live("aurora-lake-peak", "The northern sky, all night", "Polar Notes", "1.9K"),
                live("synth-studio-live", "Late session, a song from scratch", "Room Tone", "860"),
                live("aurora-lake-ice", "Ice camera, looking north", "Polar Notes", "740"),
                live("desk-setup-live", "Fixing the old desk lamp", "Bench Test", "640"),
            ),
        ),
    )
}
