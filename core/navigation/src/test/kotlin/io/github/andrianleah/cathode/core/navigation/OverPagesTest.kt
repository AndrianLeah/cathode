package io.github.andrianleah.cathode.core.navigation

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.testing.TvRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Two rows of two boxes under something: the second row has whoever comes from elsewhere begin with its first box. */
@RunWith(RobolectricTestRunner::class)
class OverPagesTest {
    @get:Rule val tv = TvRule()

    private val over = OverPages()
    private var there by mutableStateOf(false)
    private var hasSecondRow by mutableStateOf(true)
    private val boxes = List(4) { FocusRequester() }
    private val under = mutableListOf<String>()
    private val focused = mutableListOf<String>()

    @Composable
    private fun Focus(tag: String, requester: FocusRequester) = Box(
        Modifier.size(100.dp).testTag(tag).focusRequester(requester)
            .onFocusChanged { if (it.isFocused) focused += tag }.focusable(),
    )

    private fun show(startsOn: Int) {
        tv.show {
            CompositionLocalProvider(LocalOverPages provides over) {
                Box(Modifier.under(over).onPreviewKeyEvent { under += "key"; false }) {
                    Column(Modifier.focusRestorer().focusGroup()) {
                        Row { repeat(2) { Focus("box $it", boxes[it]) } }
                        if (hasSecondRow) {
                            Row(Modifier.focusProperties { onEnter = { boxes[2].requestFocus() } }.focusGroup()) {
                                repeat(2) { Focus("box ${it + 2}", boxes[it + 2]) }
                            }
                        }
                    }
                }
                StandsOver(there) {
                    val own = remember { FocusRequester() }
                    LaunchedEffect(Unit) { own.requestFocus() }
                    Box(Modifier.fillMaxSize()) { Focus("over", own) }
                }
            }
        }
        tv.compose.runOnIdle { repeat(2) { boxes[startsOn].requestFocus() } }
        tv.compose.onNodeWithTag("box $startsOn").assertIsFocused()
        focused.clear()
    }

    private fun stand(now: Boolean) {
        tv.compose.runOnIdle { there = now }
        tv.compose.waitForIdle()
    }

    @Test
    fun `the focus goes back exactly where it was`() {
        show(startsOn = 1)
        repeat(2) {
            stand(true)
            tv.compose.onNodeWithTag("over").assertIsFocused()
            stand(false)
            tv.compose.onNodeWithTag("over").assertDoesNotExist()
        }
        assertEquals(listOf("over", "box 1", "over", "box 1"), focused, "and nowhere else on its way")
    }

    @Test
    fun `also in a row that has whoever comes begin elsewhere`() {
        show(startsOn = 3)
        stand(true)
        stand(false)
        tv.compose.onNodeWithTag("box 3").assertIsFocused()
    }

    @Test
    fun `meanwhile no page gets a key, nor the focus it asks for`() {
        show(startsOn = 1)
        stand(true)
        assertTrue(over.stands)
        assertFalse(tv.compose.runOnIdle { boxes[0].requestFocus() })
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionCenter)
        tv.compose.onNodeWithTag("over").assertIsFocused()
        assertEquals(emptyList(), under)

        stand(false)
        assertFalse(over.stands)
        tv.press(Key.DirectionLeft)
        tv.compose.onNodeWithTag("box 0").assertIsFocused()
    }

    @Test
    fun `when what had it has gone meanwhile the pages say where it goes`() {
        show(startsOn = 3)
        stand(true)
        tv.compose.runOnIdle { hasSecondRow = false }
        stand(false)
        tv.compose.onNodeWithTag("box 0").assertIsFocused()
    }
}
