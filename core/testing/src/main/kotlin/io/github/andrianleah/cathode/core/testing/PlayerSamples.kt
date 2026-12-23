package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Chapter
import io.github.andrianleah.cathode.core.model.ChatMessage
import io.github.andrianleah.cathode.core.model.Comment
import io.github.andrianleah.cathode.core.model.Figure
import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.PlayerState
import io.github.andrianleah.cathode.core.model.PlaylistChoice
import io.github.andrianleah.cathode.core.model.Progress
import io.github.andrianleah.cathode.core.model.Quality
import io.github.andrianleah.cathode.core.model.Replies
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Track
import io.github.andrianleah.cathode.core.model.Tracks
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.flow.emptyFlow

/** What plays in the player's approved drawings. */
object PlayerSamples {
    private fun chapter(name: String, title: String, startS: Int) =
        Chapter(title, startS * 1_000L, Samples.pictureUrl(name))

    private fun part(kind: SegmentKind, startS: Int, endS: Int) = Segment(kind, startS * 1_000L, endS * 1_000L)

    /** Drawings 11, 13 and 14's chapters. */
    val chapters = listOf(
        chapter("aurora-lake-dusk", "Waiting for the dark", 0),
        chapter("aurora-lake-shore", "The first lights", 298),
        chapter("aurora-lake-peak", "The whole sky moves", 871),
        chapter("aurora-lake-ice", "Out on the ice", 1_307),
    )

    /** The marked parts of the drawings that have them. */
    val segments = listOf(
        part(SegmentKind.Intro, 0, 25),
        part(SegmentKind.Sponsor, 640, 710),
        part(SegmentKind.SelfPromotion, 1_110, 1_150),
        part(SegmentKind.Reminder, 1_220, 1_240),
        part(SegmentKind.Outro, 1_720, 1_810),
    )

    /** Drawing 13's row. */
    val upNext = VideoRow(
        "Up next",
        listOf(
            Samples.video(
                "coast-road-bend", "The lookout at the last bend, an hour before sunset", "Coastline Diaries",
                "214K views · 3 days ago", Badge.Text("12:46"),
            ),
            Samples.video(
                "night-sky", "A beginner's guide to night photography", "Long Exposure",
                "540K views · 1 year ago", Badge.Text("21:37"),
            ),
            Samples.video(
                "rain-window", "Twenty minutes of rain on the window", "Quiet Hours",
                "2.4M views · 1 year ago", Badge.Text("20:00"),
            ),
            Samples.video(
                "harbour-dawn-boats", "The first boat out, past the lighthouse", "Harbour Cam",
                "45K views · 6 days ago", Badge.Text("42:10"),
            ),
        ),
    )

    /** Drawings 20 and 22's: what the service says of drawing 11's video. */
    val about = About(
        channel = Channel("polar notes", "Polar Notes", "1.2M subscribers", null),
        likes = "84K",
        views = Figure("2.3M views", "2.3M"),
        published = Figure("Published on 21 Aug 2026", "21 Aug 2026"),
        description = """
            Nine nights of cloud, and then this. I walked to the same rock every evening with one camera and a flask of coffee, until the sky opened.

            Everything is in real time, with no music, only the sound of the lake.

            0:00 Waiting for the dark
            4:58 The first lights
            14:31 The whole sky moves
            21:47 Out on the ice

            Thank you to everyone who lent me a boat, a sofa or a dry pair of gloves.

            Filmed over nine nights at the end of August with one camera and one lens. Nothing is sped up. The stars you see near the end are not a second exposure: the ice was that clear.

            I am asked most weeks where this is. The people who live on that shore were kind to me and it has one road, so I will only say that it is north, and that there are many lakes like it.

            If you go looking for one: take more batteries than you think, tell somebody where you are, and stay for the hour after you want to leave.

            Next month: the same lake, frozen.
        """.trimIndent(),
        comments = null,
        chat = null,
    )

    /** Those of draft 01, to drawing 19's first comment. */
    val replies = listOf(
        wrote("Polar Notes", "3 months ago", "That is the minute I dropped the flask. You can hear it if you turn it up.", likes = "310"),
        wrote("Night Ferry", "3 months ago", "I heard it! I thought it was the ice."),
        wrote(
            "Marsh Lantern", "2 months ago",
            "Where were you for those thirty years? We are an hour north of the lake and it does this maybe twice each winter.",
        ),
    )

    /** Drawing 19's. */
    val comments = listOf(
        wrote(
            "Frost and Fern", "3 months ago",
            "Paused at 14:31 and just sat there for a minute. Thirty years under this sky and I have never seen it do that.",
            likes = "1.2K",
        ).copy(replies = Replies("24 replies", Pages { Page(replies, null) })),
        wrote(
            "Marsh Lantern", "2 months ago",
            "The reflection at the start isn't a trick. The lake really is that still in September, we camp on the far side every year.",
        ),
        wrote("Quiet Commuter", "4 months ago", "Nine nights! I would have gone home after two."),
        wrote("Ada and the Kites", "3 weeks ago", "What lens was this? The stars stay sharp right into the corners."),
    )

    /** Draft 02's, taller than there is room. */
    val longComment = wrote(
        "Low Tide Diary", "2 weeks ago",
        """
            My father kept the light on the point for eleven years, and he used to say the sky up there has two kinds of quiet: the one before the snow and the one before this. I didn't believe him until I was nineteen.

            We stood on the slip in our socks because nobody had thought to put boots on. My sister counted out loud how long the green stayed, and got to four hundred before she fell asleep on the nets.

            He has been gone six years. I put this on tonight, turned the lamp off, and counted too. Four hundred and twelve, for what it's worth, before the cloud came back in over the hill and
        """.trimIndent(),
    )

    private fun wrote(author: String, age: String, text: String, likes: String = "") = Comment("$author, $age", author, null, age, text, likes, null)

    /** Drawing 17's. */
    val playlists = listOf(
        PlaylistChoice("WL", "Watch later", has = false),
        PlaylistChoice("night-skies", "Night skies", has = true),
        PlaylistChoice("quiet-evenings", "Quiet evenings", has = false),
        PlaylistChoice("weekend-trips", "Weekend trips", has = false),
    )

    private val english = Track("en", "English")
    private val italian = Track("it", "Italian")
    private val german = Track("de", "German")

    /** Drawing 11's video, with the choices of drawings 16 and 18. */
    val video: PlayerState = PlayerState(
        video = Samples.home[0].cards[2],
        phase = Phase.Playing,
        hasPicture = true,
        chapters = chapters,
        upNext = upNext,
        quality = Quality(2160, listOf(1440, 1080, 720, 480, 360)),
        audio = Tracks(listOf(english, italian, german), english),
        captions = Tracks(listOf(english, Track("en-auto", "English", automatic = true), italian, german)),
        about = about,
    )

    /** 12:34 of 30:10. */
    val progress = Progress(positionMs = 754_000, durationMs = 1_810_000, bufferedMs = 910_000)

    /** Drawing 21's, the newest last. */
    val chat = listOf(
        "Early Kettle" to "good morning from a very cold kitchen",
        "Nan's Radio" to "who else has this on while they work",
        "Tide Table" to "high water in ten minutes",
        "Gull Counter" to "the loud one is on the left mast again",
        "Small Harbour" to "that sunrise though",
        "Marsh Lantern" to "I come here every day before the school run, it's the best part of the morning",
        "Tide Table" to "the red boat is back!",
        "Two Sugars" to "look at the light on the water now",
    ).mapIndexed { index, (author, text) -> ChatMessage("$index", author, null, text) }

    /** Drawing 12's stream, 5:41:07 in. */
    val live: PlayerState = PlayerState(
        video = Samples.live[0].cards[2],
        phase = Phase.Playing,
        hasPicture = true,
        live = true,
        upNext = upNext,
        quality = Quality(1080, listOf(720, 480)),
        about = About(
            channel = Channel("harbour cam", "Harbour Cam", "310K subscribers", null),
            likes = "2.1K", views = Figure("1.1K watching", "1.1K"), published = Figure("Started streaming on 12 Aug 2026", "12 Aug 2026"),
            description = "The harbour, all day and all night.", comments = null, chat = emptyFlow(),
        ),
    )
    val liveProgress = Progress(positionMs = 20_467_000, durationMs = 20_467_000, bufferedMs = 20_467_000)

    /** The video of the drawings with Subscribe, like and dislike, 3:42:18 in; how you stand with it is the test's to say. */
    val beach: PlayerState = PlayerState(
        video = Samples.video("beach-noon", "Ten hours on an empty beach", "Quiet Hours", "5.6M views · 2 years ago", Badge.Text("10:00:00")),
        phase = Phase.Playing,
        hasPicture = true,
        chapters = listOf(0, 5_938, 13_250, 17_312, 26_000).mapIndexed { i, startS -> chapter("beach-noon", "Part ${i + 1}", startS) },
        upNext = upNext,
        quality = Quality(1080, listOf(720, 480)),
        captions = Tracks(listOf(english)),
        about = About(
            channel = Channel("quiet hours", "Quiet Hours", "3.4M subscribers", null),
            likes = "120K", views = Figure("5.6M views", "5.6M"), published = Figure("Published on 14 Jun 2024", "14 Jun 2024"),
            description = "Ten hours, one beach, nobody.", comments = Pages { Page(emptyList(), null) }, chat = null,
        ),
    )
    val beachProgress = Progress(positionMs = 13_338_000, durationMs = 36_000_000, bufferedMs = 18_105_000)
}
