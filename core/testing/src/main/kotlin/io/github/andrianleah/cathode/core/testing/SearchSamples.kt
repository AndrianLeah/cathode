package io.github.andrianleah.cathode.core.testing

import io.github.andrianleah.cathode.core.model.Badge
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.Playlist
import io.github.andrianleah.cathode.core.model.Video

/** What the drawings and drafts of Search find. The first row has no title: what was searched for is the page's. */
object SearchSamples {
    private fun cabin(name: String, title: String, length: String, details: String) =
        Samples.video(name, title, "Slow Timber", details, Badge.Text(length))

    private val roof = cabin("cabin-roof", "Building a cabin by hand, week twelve: the roof goes on", "31:54", "380K views · 8 days ago")
    private val finished = cabin("cabin-roof-boards", "Week thirteen: the cabin is finished", "41:25", "455K views · 1 day ago")
    private val walls = cabin("cabin-roof-walls", "Week ten: cutting every joint for the walls", "28:40", "402K views · 3 weeks ago")
    private val gables = cabin("cabin-roof-gables", "Week eleven: the ridge beam, measured twice", "33:08", "367K views · 2 weeks ago")
    private val trail = Samples.video(
        "autumn-trail", "Riding the ridge trail before the first snow", "Two Wheels North", "640K views · 1 month ago", Badge.Text("24:05"),
    )
    private val oven = Samples.video(
        "sourdough-oven", "The first loaf from the new oven", "Crumb Club", "72K views · 4 days ago", Badge.Text("14:02"),
    )

    /** One of the videos of [Samples], as a search finds it: not watched yet. */
    private fun known(name: String) = (Samples.home + Samples.live).flatMap { it.cards }.first { it.id == name }.copy(watched = null)

    private fun first(vararg cards: Card) = CardRow(title = "", cards.toList())

    private val alsoWatched = CardRow<Card>(
        "People also watched", listOf(known("river-canyon"), known("sourdough"), trail, known("desk-setup")),
    )

    /** What drawing 5 finds while you type, and drawing 6 once you searched. */
    val cabins: List<CardRow<Card>> = listOf(first(roof, finished, walls, gables), alsoWatched)

    /** Draft 6's: a channel and a playlist among the videos. */
    val slowTimber: List<CardRow<Card>> = listOf(
        first(
            Channel("slow timber", "Slow Timber", "412K subscribers", pictureUrl = null),
            roof,
            Playlist("every week", "Building a cabin by hand, every week", "Slow Timber", "17 videos", Samples.pictureUrl("cabin-roof-boards")),
            walls,
        ),
        alsoWatched,
    )

    /** Draft 4's. */
    val coffee: List<CardRow<Card>> = listOf(first(known("sourdough"), oven, known("synth-studio"), known("desk-setup")))

    /** Drawing 7's. */
    val northernLights: List<CardRow<Card>> = listOf(
        first(
            known("aurora-lake").named("Северное сияние над спокойным озером"),
            known("night-sky").named("Как снимать ночное небо: с чего начать"),
            known("night-sky-meteors").named("Звездопад, всю ночь"),
            known("harbour-dawn-lamps").named("В гавани зажигаются огни"),
        ),
    )

    private fun Video.named(title: String) = copy(title = title)
}
