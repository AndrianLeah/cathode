package io.github.andrianleah.cathode.feature.search

import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.cathode.core.designsystem.component.CardSize
import io.github.andrianleah.cathode.core.designsystem.component.LocalCardSize
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.model.Card
import io.github.andrianleah.cathode.core.model.CardRow
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeSearch
import io.github.andrianleah.cathode.core.testing.RailSamples
import io.github.andrianleah.cathode.core.testing.SearchSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Draws Search as the drawings and drafts of the same names have it, to set beside them. */
@RunWith(RobolectricTestRunner::class)
class SearchPictureTest {
    @get:Rule val tv = TvRule()

    private lateinit var model: SearchModel
    private val ear = FakeEar()
    private val searchKey = SearchKey()

    private fun show(past: List<String> = emptyList(), suggested: List<String> = emptyList(), found: List<CardRow<Card>> = emptyList()) {
        val search = FakeSearch(past)
        search.suggested = { suggested }
        search.found = { flowOf(found) }
        show(search)
    }

    private var cards = CardSize.Default

    private fun show(search: FakeSearch) {
        model = SearchModel(search, FakeConnection(), SavedStateHandle())
        tv.show {
            CathodeTheme {
                CompositionLocalProvider(LocalCardSize provides cards) { SearchPage(model, ear, searchKey, onOpen = {}) }
                Rail(RailSamples.signedIn, selected = 1, open = false, onSelect = {})
            }
        }
        pass()
    }

    private fun pass() {
        shadowOf(Looper.getMainLooper()).idleFor(600, TimeUnit.MILLISECONDS)
        tv.compose.waitForIdle()
    }

    private fun type(words: String) {
        tv.compose.runOnIdle { model.type(words) }
        pass()
    }

    private val past = listOf("cabin by hand", "rain on a window", "northern lights live", "sourdough")
    private val cabins = SearchSamples.cabins

    @Test
    fun `just opened, then a past search`() {
        show(past)
        tv.savePicture("01-search-just-opened")
        tv.press(Key.DirectionRight, times = 7)
        tv.savePicture("02-search-a-past-search-and-how-it-goes")
    }

    @Test
    fun typing() {
        show(past, listOf("cabin in the snow", "cable car over the valley", "cabinet from one oak board"), cabins)
        tv.press(Key.DirectionDown)
        type("cab")
        tv.savePicture("05-search-typing")
        tv.press(Key.DirectionDown, times = 2)
        tv.waitForTone(TONE)
        tv.savePicture("06-search-results")
    }

    @Test
    fun `typing, with Compact cards`() {
        cards = CardSize.Compact
        show(past, listOf("cabin in the snow", "cable car over the valley", "cabinet from one oak board"), cabins)
        tv.press(Key.DirectionDown)
        type("cab")
        assertEquals(380f, tv.bounds("picture", inside = "card 0 0").width)
        tv.savePicture("search-typing-compact")
    }

    @Test
    fun `digits and signs`() {
        show(suggested = listOf("cabin 10x12", "cabin 100 years old", "cabin 1 week build", "cabin 12 volt lights"), found = cabins)
        type("cabin 1")
        tv.press(Key.DirectionDown, times = 2)
        tv.press(Key.DirectionRight, times = 2)
        tv.press(Key.DirectionCenter)
        tv.press(Key.DirectionUp, times = 3)
        tv.press(Key.DirectionLeft, times = 9)
        tv.savePicture("03-search-digits-and-signs")
    }

    @Test
    fun accents() {
        show(listOf("caffè fatto in casa"), listOf("caffè con la moka", "caffè jazz", "caffè freddo"), SearchSamples.coffee)
        type("caffè")
        tv.press(Key.DirectionDown, times = 2)
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionCenter)
        tv.press(Key.DirectionUp, times = 3)
        tv.savePicture("04-search-accents")
    }

    @Test
    fun `results on their way`() {
        show(FakeSearch().apply { found = { flow { awaitCancellation() } } })
        tv.compose.mainClock.autoAdvance = false // The shape that turns while it waits never ends.
        tv.compose.runOnUiThread { model.choose("cabin by hand") }
        tv.compose.mainClock.advanceTimeBy(2_000)
        tv.savePicture("05-search-results-on-their-way")
    }

    @Test
    fun `a channel and a playlist among the results`() {
        show(found = SearchSamples.slowTimber)
        tv.compose.runOnIdle { model.choose("slow timber") }
        pass()
        tv.savePicture("06-search-a-channel-and-a-playlist-among-the-results")
    }

    @Test
    fun `a channel and a playlist among them, with Compact cards`() {
        cards = CardSize.Compact
        show(found = SearchSamples.slowTimber)
        tv.compose.runOnIdle { model.choose("slow timber") }
        pass()
        tv.savePicture("search-a-channel-compact")
    }

    @Test
    fun `nothing found`() {
        show()
        tv.compose.runOnIdle { model.choose("cabni bye hnad") }
        pass()
        tv.savePicture("07-search-nothing-found")
    }

    @Test
    fun `by voice`() {
        show()
        tv.compose.runOnIdle { searchKey.press() }
        pass()
        ear.says(Heard.Level(1f))
        pass()
        tv.savePicture("08-search-listening")
        ear.says(Heard.SoFar("cabin in the"))
        pass()
        tv.savePicture("08-search-the-words-as-you-say-them")
    }

    @Test
    fun `by voice, not understood`() {
        show()
        tv.compose.runOnIdle { searchKey.press() }
        pass()
        ear.fails(Deaf.Why.NotUnderstood)
        pass()
        tv.savePicture("09-search-not-understood")
    }

    @Test
    fun cyrillic() {
        RuntimeEnvironment.setQualifiers("+ru")
        val rest = listOf("над озером", "прямой эфир", "как снимать")
        show(listOf("северное сияние"), rest.map { "северное сияние $it" }, SearchSamples.northernLights)
        type("северное си")
        tv.savePicture("07-search-cyrillic")
    }

    private companion object {
        /** On the first card, beside its picture. */
        val TONE = Rect(165f, 400f, 172f, 460f)
    }
}
