package io.github.andrianleah.cathode.feature.search

import android.view.KeyEvent
import android.view.View
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeSearch
import io.github.andrianleah.cathode.core.testing.SearchSamples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The headline, as Android's own keyboard types in it. */
@RunWith(RobolectricTestRunner::class)
class TypedByAndroidTest {
    @get:Rule val tv = TvRule()

    private val search = FakeSearch().apply { found = { flowOf(SearchSamples.cabins) } }
    private lateinit var model: SearchModel
    private lateinit var view: View

    /** The page with [words] typed, and Android's keyboard asked for. */
    private fun show(words: String) {
        model = SearchModel(search, FakeConnection(), SavedStateHandle())
        model.type(words)
        tv.show {
            view = LocalView.current
            CathodeTheme { SearchPage(model, FakeEar(), SearchKey(), onOpen = {}) }
        }
        tv.compose.onNodeWithContentDescription(KEY).requestFocus()
        tv.press(Key.DirectionCenter)
    }

    /** Has Android say whether its keyboard is on the screen. */
    private fun keyboard(shows: Boolean) {
        tv.compose.waitForIdle()
        tv.compose.runOnUiThread {
            ViewCompat.dispatchApplyWindowInsets(
                view,
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, if (shows) 500 else 0))
                    .setVisible(WindowInsetsCompat.Type.ime(), shows)
                    .build(),
            )
        }
        tv.compose.waitForIdle()
    }

    private val field get() = tv.compose.onNode(hasSetTextAction())
    private fun hasKeys() = tv.compose.onAllNodes(hasTestTag("key 0 0")).fetchSemanticsNodes().any { it.layoutInfo.isPlaced }

    private fun assertBackAtKeys(words: String) {
        assertTrue(hasKeys())
        tv.compose.onNodeWithContentDescription(KEY).assertIsFocused()
        assertEquals(words, model.words.value)
        field.assertDoesNotExist()
    }

    @Test
    fun `it opens on the headline with the words in it, where they stood`() {
        show("caffè")
        field.assertIsFocused().assertTextEquals("caffè")
        assertFalse(hasKeys())
        assertEquals(176f to 48f, tv.bounds("words").run { left to top })
        assertEquals(128f, tv.bounds("words").height)
    }

    @Test
    fun `Enter searches for what was typed`() {
        show("caf")
        field.performTextInput("é נייר")
        field.performImeAction()
        assertEquals("café נייר", model.words.value)
        assertEquals("café נייר" to false, search.asked.last())
        tv.compose.onNodeWithTag("card 0 0").assertIsFocused()
    }

    @Test
    fun `Enter with nothing typed returns to Cathode's`() {
        show("")
        field.performImeAction()
        assertBackAtKeys("")
    }

    @Test
    fun `once Android's keyboard is gone Cathode's is back, with what was typed`() {
        show("cab")
        keyboard(shows = true)
        field.performTextInput("in")
        assertFalse(hasKeys())
        keyboard(shows = false)
        assertBackAtKeys("cabin")
    }

    @Test
    fun `one Back is enough where Android does not say that its keyboard is gone`() {
        show("cab")
        field.performTextInput("in")
        // The way of a key before Android's keyboard has it.
        listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
            tv.compose.runOnIdle { assertTrue(view.dispatchKeyEventPreIme(KeyEvent(action, KeyEvent.KEYCODE_BACK))) }
        }
        assertBackAtKeys("cabin")
    }

    @Test
    fun `so it is with Back, on a TV that shows none`() {
        show("cab")
        field.performTextInput("in")
        tv.back()
        assertBackAtKeys("cabin")
        assertFalse(tv.left)
    }

    @Test
    fun `it types no more letters than Cathode's`() {
        show("a".repeat(199))
        field.performTextInput("b")
        field.performTextInput("c")
        assertEquals("a".repeat(199) + "b", model.words.value)
    }

    private companion object {
        const val KEY = "Android's keyboard"
    }
}
