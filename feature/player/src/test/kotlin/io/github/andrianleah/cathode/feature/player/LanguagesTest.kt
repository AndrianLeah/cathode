package io.github.andrianleah.cathode.feature.player

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.cathode.core.model.Opinion
import io.github.andrianleah.cathode.core.model.Page
import io.github.andrianleah.cathode.core.model.Pages
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.YourSide
import io.github.andrianleah.cathode.core.testing.PlayerSamples
import io.github.andrianleah.cathode.core.testing.assertFits
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test
import java.util.Locale

/** The player in every language Cathode speaks. */
class LanguagesTest : PlayerScreenTest() {
    private val russian = Locale.forLanguageTag("ru")

    private fun assertFits() = tv.assertFits { speaks = it }

    /** What shows, in the two languages with the longest words. */
    private fun save(name: String, wait: () -> Unit = {}) = listOf(Locale.GERMAN, russian).forEach {
        speaks = it
        wait()
        later(1_000)
        tv.savePicture("$name-${it.language}")
    }

    /** Waits for the comments, which are laid out on a thread of their own. */
    private fun areThere() = tv.compose.waitUntil(5_000) { tv.placed(hasTestTag("comment")).isNotEmpty() }

    private fun showYours(yours: YourSide) {
        player.state.value = PlayerSamples.video.run {
            copy(yours = yours, about = about?.copy(comments = Pages { Page(PlayerSamples.comments, null) }))
        }
        player.yourPlaylists = MutableStateFlow(PlayerSamples.playlists)
        show()
    }

    @Test
    fun `settings and captions fit`() {
        show()
        openSettings()
        assertFits()
        save("settings")
        speaks = Locale.ENGLISH
        tv.back()
        tv.back()
        calls()
        openCaptions()
        assertFits()
    }

    @Test
    fun `the description fits, and the channel's card`() {
        showYours(YourSide(subscribed = true, Opinion.None))
        open("description")
        assertFits()
        save("description")
        speaks = Locale.ENGLISH
        pressOk()
        assertPane("channel pane")
        assertFits()
        save("channel")
        change { it.copy(yours = YourSide(subscribed = false, Opinion.None)) }
        assertFits()
    }

    @Test
    fun `comments and playlists fit`() {
        showYours(YourSide(subscribed = true, Opinion.None))
        open("comments")
        areThere()
        assertFits()
        save("comments", wait = ::areThere)
        speaks = Locale.ENGLISH
        tv.back()
        tv.back()
        calls()
        open("save")
        assertFits()
    }

    @Test
    fun `the buttons that skip fit, whatever they skip`() {
        player.state.value = PlayerSamples.video.copy(segments = PlayerSamples.segments)
        show()
        SegmentKind.entries.forEach { kind ->
            change { it.copy(segments = PlayerSamples.segments.map { part -> part.copy(kind = kind) }) }
            tv.compose.runOnIdle { player.progress.value = player.progress.value.copy(positionMs = 640_000L) }
            later(500)
            assertThere("skip")
            assertFits()
            tv.compose.runOnIdle { player.progress.value = player.progress.value.copy(positionMs = 0) }
            later(500)
        }
    }

    @Test
    fun `and so does the note that says what was skipped`() = SegmentKind.entries.forEach { kind ->
        change { PlayerSamples.video.copy(video = it.video?.copy(id = "$kind"), segments = PlayerSamples.segments.map { part -> part.copy(kind = kind) }) }
        skips = setOf(kind)
        if (kind.ordinal == 0) show()
        for (ms in listOf(638_000L, 638_500L, 639_000L, 639_500L, 640_000L)) {
            tv.compose.runOnIdle { player.progress.value = player.progress.value.copy(positionMs = ms) }
            later(100)
        }
        assertThere("skipped")
        assertFits()
    }

    @Test
    fun `what stands in the video's place fits`() {
        show()
        listOf(Phase.Failed("no"), Phase.Upcoming("Live in 25 minutes")).forEach { phase ->
            change { it.copy(phase = phase) }
            later(1_000)
            assertThere("message title")
            assertFits()
        }
        speaks = Locale.ENGLISH
        change { it.copy(phase = Phase.Playing) }
        connection.online.value = false
        change { it.copy(phase = Phase.Loading) }
        later(11_000)
        tv.compose.onNodeWithTag("message title").assertTextEquals("You're offline")
        assertFits()
        save("offline")
    }
}
