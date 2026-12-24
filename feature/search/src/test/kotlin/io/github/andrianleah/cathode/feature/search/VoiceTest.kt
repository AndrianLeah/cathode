package io.github.andrianleah.cathode.feature.search

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.FakeSearch
import io.github.andrianleah.cathode.core.testing.SearchSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import io.github.andrianleah.cathode.core.testing.assertFits
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Searching by voice, from the key that starts it to what it finds, or why it does not. */
@RunWith(RobolectricTestRunner::class)
class VoiceTest {
    @get:Rule val tv = TvRule()

    private val search = FakeSearch().apply { found = { flowOf(SearchSamples.cabins) } }
    private val searchKey = SearchKey()
    private val screen = FakeScreen()
    private val aside = FocusRequester()
    private val quiet = Quiet()
    private val android = Android()
    private lateinit var model: SearchModel
    private var speaks by mutableStateOf(Locale.ENGLISH)
    private lateinit var activity: Activity

    /** Android's own question, whether Cathode may use the microphone, which the test answers. */
    private class Android : ActivityResultRegistry(), ActivityResultRegistryOwner {
        override val activityResultRegistry = this
        val asked = mutableListOf<Any?>()
        private var question = 0

        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            asked += input
            question = requestCode
        }

        fun answers(allowed: Boolean) = dispatchResult(question, allowed)
    }

    private fun show(ear: FakeEar) {
        model = SearchModel(search, FakeConnection(), SavedStateHandle())
        tv.show {
            activity = LocalContext.current as Activity
            CompositionLocalProvider(LocalLifecycleOwner provides screen, LocalActivityResultRegistryOwner provides android) {
                CathodeTheme {
                    LaunchedEffect(Unit) { quiet.count() }
                    WithLanguage(speaks) { CompositionLocalProvider(LocalQuiet provides quiet) { SearchPage(model, ear, searchKey, onOpen = {}) } }
                    Box(Modifier.size(10.dp).focusRequester(aside).focusable())
                }
            }
        }
    }

    private fun pressVoiceKey() {
        tv.compose.onNodeWithContentDescription("Speak").requestFocus()
        tv.press(Key.DirectionCenter)
        tv.compose.waitForIdle()
    }

    private fun showListening() = FakeEar().also {
        show(it)
        pressVoiceKey()
        assertListens(it, true)
    }

    private fun FakeEar.hears(vararg heard: Heard) {
        says(*heard)
        tv.compose.waitForIdle()
    }

    private fun assertListens(ear: FakeEar, listens: Boolean) = assertEquals(listens, tv.compose.runOnIdle { ear.listens })
    private fun assertSays(text: String) = tv.compose.onNodeWithText(text, useUnmergedTree = true).assertExists()
    private fun hasKeyboard() = tv.compose.onAllNodes(hasTestTag("key 0 0")).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }

    /** The keyboard is back, with the focus on [key], and nobody listens any more. */
    private fun assertBackAtKeys(ear: FakeEar, key: String = "Speak") {
        assertListens(ear, false)
        tv.compose.onNodeWithContentDescription(key).assertIsFocused()
        assertEquals("", model.words.value)
        assertEquals(emptyList(), search.asked)
    }

    private fun isQuietAfter(ms: Long): Boolean {
        tv.compose.mainClock.advanceTimeBy(ms)
        return tv.compose.runOnIdle { quiet.now.value }
    }

    @Test
    fun `nothing comes over the page by itself while you speak, nor over Android's keyboard, whose keys are not heard here`() {
        show(FakeEar())
        assertTrue(isQuietAfter(3_000))
        for (key in listOf("Speak", "Android's keyboard")) {
            tv.compose.onNodeWithContentDescription(key).requestFocus()
            tv.press(Key.DirectionCenter)
            tv.compose.waitForIdle()
            assertFalse(isQuietAfter(10_000), key)
            tv.back()
            tv.compose.waitForIdle()
            assertTrue(isQuietAfter(3_000), key)
        }
    }

    @Test
    fun `it listens alone on the page, and shows the words as they come`() {
        val ear = showListening()
        assertSays("Listening")
        assertSays("Say a title, a channel or a topic")
        assertFalse(hasKeyboard())
        tv.compose.onNodeWithTag("words").assertDoesNotExist()
        tv.compose.onNodeWithTag("listens").assertIsFocused()

        ear.hears(Heard.Level(1f), Heard.SoFar("cabin in the"))
        assertSays("cabin in the")
        tv.compose.onNodeWithText("Listening").assertDoesNotExist()
        assertEquals(320f, tv.bounds("swell").width, 1f)
    }

    @Test
    fun `all the words are searched for`() {
        showListening().hears(Heard.SoFar("cabin in the"), Heard.All("cabin in the snow"))
        assertEquals(listOf("cabin in the snow" to false), search.asked)
        assertEquals("cabin in the snow", model.words.value)
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
        assertFalse(hasKeyboard())
    }

    @Test
    fun `OK takes what is heard so far, and before anything is heard does nothing`() {
        val ear = showListening()
        tv.press(Key.DirectionCenter)
        assertListens(ear, true)
        ear.hears(Heard.SoFar("cabin"))
        tv.press(Key.DirectionCenter)
        assertListens(ear, false)
        assertEquals(listOf("cabin" to false), search.asked)
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
    }

    @Test
    fun `Back lets the microphone go, and returns to the keyboard`() {
        val ear = showListening()
        ear.hears(Heard.SoFar("cabin"))
        tv.back()
        assertBackAtKeys(ear)
        assertFalse(tv.left)
    }

    @Test
    fun `so does leaving Cathode`() {
        val ear = showListening()
        tv.compose.runOnIdle { screen.leave() }
        tv.compose.runOnIdle { screen.comeBack() }
        assertBackAtKeys(ear)
    }

    @Test
    fun `it does so at once, when no frame may follow`() {
        val ear = showListening()
        tv.compose.mainClock.autoAdvance = false
        tv.compose.runOnUiThread { screen.leave() }
        assertListens(ear, false)
    }

    @Test
    fun `and going to the rail`() {
        val ear = showListening()
        tv.compose.runOnIdle { aside.requestFocus() }
        assertListens(ear, false)
        assertTrue(hasKeyboard())
    }

    @Test
    fun `after ten seconds of silence it says so, and OK listens once more`() {
        val ear = showListening()
        tv.compose.mainClock.advanceTimeBy(10_100)
        assertSays("Didn't catch that")
        assertSays("Say it again, close to the remote's microphone.")
        assertListens(ear, false)

        tv.press(Key.DirectionCenter)
        assertListens(ear, true)
        assertSays("Listening")
    }

    @Test
    fun `without a connection it says so, and any other failure too`() {
        val ear = showListening()
        ear.fails(Deaf.Why.Offline)
        assertSays("You're offline")
        tv.press(Key.DirectionCenter)
        assertListens(ear, true)
        ear.fails(Deaf.Why.Broken)
        assertSays("Something went wrong")
        tv.back()
        assertBackAtKeys(ear)
    }

    @Test
    fun `Android asks about the microphone the first time only`() {
        val ear = FakeEar(mayListen = false)
        show(ear)
        assertEquals(emptyList(), android.asked)
        pressVoiceKey()
        assertEquals(listOf<Any?>(Manifest.permission.RECORD_AUDIO), android.asked)
        assertEquals(0, ear.times)

        ear.mayListen = true
        tv.compose.runOnIdle { android.answers(true) }
        assertListens(ear, true)
        tv.back()
        pressVoiceKey()
        assertEquals(2 to 1, ear.times to android.asked.size)
    }

    @Test
    fun `without the microphone it leads to Android's settings, and once allowed there listens at once`() {
        val ear = FakeEar(mayListen = false)
        show(ear)
        pressVoiceKey()
        tv.compose.runOnIdle { android.answers(false) }
        assertSays("Cathode can't hear you")
        assertSays("Allow the microphone in Android's settings to search by voice.")
        tv.savePicture("10-search-the-microphone-is-not-allowed")
        tv.press(Key.DirectionCenter)
        val opened: Intent = shadowOf(activity).nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS to "package:${activity.packageName}", opened.action to opened.dataString)

        tv.compose.runOnIdle { screen.leave() }
        tv.compose.runOnIdle { screen.comeBack() }
        assertSays("Cathode can't hear you")

        tv.compose.runOnIdle { screen.leave() }
        ear.mayListen = true
        tv.compose.runOnIdle { screen.comeBack() }
        assertListens(ear, true)
    }

    @Test
    fun `the search key listens too, from the results as well`() {
        val ear = FakeEar()
        show(ear)
        tv.compose.runOnIdle { searchKey.press() }
        assertListens(ear, true)
        ear.hears(Heard.All("cabin"))
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()

        tv.compose.runOnIdle { searchKey.press() }
        assertListens(ear, true)
        ear.hears(Heard.All("northern lights"))
        assertEquals(listOf("cabin" to false, "northern lights" to false), search.asked)
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
    }

    @Test
    fun `what it says fits in every language`() {
        val ear = FakeEar(mayListen = false)
        show(ear)
        pressVoiceKey()
        tv.compose.runOnIdle { android.answers(false) }
        assertSays("Cathode can't hear you")
        tv.assertFits { speaks = it }

        ear.mayListen = true
        tv.compose.runOnIdle { searchKey.press() }
        assertListens(ear, true)
        tv.assertFits { speaks = it }
        ear.fails(Deaf.Why.NotUnderstood)
        tv.compose.waitForIdle()
        assertListens(ear, false)
        tv.assertFits { speaks = it }
    }

    @Test
    fun `the search key listens once more when nothing was heard, and asks again for the microphone`() {
        val ear = FakeEar(mayListen = false)
        show(ear)
        pressVoiceKey()
        tv.compose.runOnIdle { android.answers(false) }
        tv.compose.runOnIdle { searchKey.press() }
        assertEquals(2, tv.compose.runOnIdle { android.asked.size })

        ear.mayListen = true
        tv.compose.runOnIdle { android.answers(true) }
        assertListens(ear, true)
        ear.fails(Deaf.Why.NotUnderstood)
        assertSays("Didn't catch that")
        tv.compose.runOnIdle { searchKey.press() }
        assertListens(ear, true)
        tv.compose.onNodeWithTag("listens").assertIsFocused()
    }

    @Test
    fun `a search key pressed before the page is there listens as it opens, once`() {
        searchKey.press()
        val ear = FakeEar()
        show(ear)
        assertListens(ear, true)
        tv.back()
        assertBackAtKeys(ear, key = "g")
        assertEquals(1, ear.times)
    }

    @Test
    fun `on a TV that cannot hear there is no voice key, and the search key leads to the keyboard`() {
        show(FakeEar(isThere = false))
        tv.compose.onNodeWithContentDescription("Speak").assertDoesNotExist()
        tv.compose.runOnIdle { model.choose("cabin") }
        tv.compose.waitForIdle()
        assertFalse(hasKeyboard())
        tv.compose.runOnIdle { searchKey.press() }
        tv.compose.waitForIdle()
        assertTrue(hasKeyboard())
    }
}
