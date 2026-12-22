package io.github.andrianleah.cathode.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ShellTest {
    @get:Rule val tv = TvRule()

    @Serializable internal data object OtherRoute
    @Serializable internal data object WholeRoute

    /** Two rows of three boxes; it takes the focus where it left it, as every page does. */
    @Composable
    private fun Page(name: String) {
        var last by rememberSaveable { mutableIntStateOf(0) }
        val own = requesters.getValue(name)
        LaunchedEffect(Unit) { own[last].requestFocus() }
        Column(Modifier.padding(start = 100.dp)) {
            repeat(2) { row ->
                Row {
                    repeat(3) { column ->
                        val box = row * 3 + column
                        Box(
                            Modifier.size(100.dp).testTag("$name $box").focusRequester(own[box])
                                .onFocusChanged { if (it.isFocused) last = box }.focusable(),
                        )
                    }
                }
            }
        }
    }

    private val requesters = listOf("home", "other", "whole").associateWith { List(6) { FocusRequester() } }
    private var homeUsesBack by mutableStateOf(false)
    private lateinit var navController: NavController

    private val home = object : FeatureEntry {
        override val railEntry = RailEntry(HomeRoute, android.R.string.ok, R.drawable.symbol_home, R.drawable.symbol_home_filled, 2)

        override fun NavGraphBuilder.register(navController: NavController) {
            composable<HomeRoute> {
                Page("home")
                BackHandler(homeUsesBack) { homeUsesBack = false }
            }
        }
    }
    private val other = object : FeatureEntry {
        override val railEntry =
            RailEntry(OtherRoute, android.R.string.cancel, R.drawable.symbol_live_tv, R.drawable.symbol_live_tv_filled, 4)

        override fun NavGraphBuilder.register(navController: NavController) {
            composable<OtherRoute> { Page("other") }
        }
    }
    private val whole = object : FeatureEntry {
        override val fullScreen = setOf(WholeRoute::class)

        override fun NavGraphBuilder.register(navController: NavController) {
            this@ShellTest.navController = navController
            composable<WholeRoute> { Page("whole") }
        }
    }

    private fun show() = tv.show { CathodeTheme { Shell(setOf(other, home, whole)) } }

    private fun assertFocused(tag: String) = tv.compose.onNodeWithTag(tag).assertIsFocused().let { }

    private fun toOther() {
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter)
        assertFocused("other 0")
    }

    @Test
    fun `Left with nothing to the left opens the rail, on the chosen section`() {
        show()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionLeft)
        assertFocused("home 0")

        tv.press(Key.DirectionLeft)
        assertFocused("rail item 0")
        assertEquals(48f, tv.bounds("rail item 0").top)
    }

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun `on a TV in a right-to-left language everything stays where the remote expects it`() {
        show()
        assertEquals(200f, tv.bounds("home 0").left)
        tv.press(Key.DirectionRight)
        assertFocused("home 1")
        assertEquals(400f, tv.bounds("home 1").left)

        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("rail item 0")
        assertEquals(24f, tv.bounds("rail item 0").left)
    }

    @Test
    fun `a held Left stops at the page's edge`() {
        show()
        tv.press(Key.DirectionRight, times = 2)

        tv.hold(Key.DirectionLeft, ms = 3_000)
        assertFocused("home 0")

        tv.press(Key.DirectionLeft)
        assertFocused("rail item 0")
    }

    @Test
    fun `the other keys never enter the closed rail`() {
        show()
        tv.press(Key.DirectionUp)
        assertFocused("home 0")
        tv.press(Key.DirectionDown, times = 3)
        assertFocused("home 3")
    }

    @Test
    fun `Right and Back close the rail, and the focus returns where it was`() {
        show()
        tv.press(Key.DirectionDown)
        listOf({ tv.press(Key.DirectionRight) }, { tv.back() }).forEach { close ->
            tv.press(Key.DirectionLeft)
            tv.press(Key.DirectionDown)
            assertFocused("rail item 1")

            close()

            assertFocused("home 3")
        }
        assertEquals(false, tv.left)
    }

    @Test
    fun `Back closes the rail before the page under it hears of it`() {
        homeUsesBack = true
        show()
        tv.press(Key.DirectionLeft)
        tv.back()
        assertFocused("home 0")
        assertEquals(true, homeUsesBack)
    }

    @Test
    fun `OK shows another section, with the focus in it, and only closes on the same one`() {
        show()
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionCenter)
        assertFocused("home 3")

        toOther()
        tv.compose.onNodeWithTag("home 3").assertDoesNotExist()
        tv.press(Key.DirectionLeft)
        assertFocused("rail item 1")
    }

    @Test
    fun `a page that asks for the focus waits until the rail closes`() {
        show()
        tv.press(Key.DirectionLeft)
        tv.compose.runOnIdle { requesters.getValue("home")[4].requestFocus() }
        assertFocused("rail item 0")

        tv.press(Key.DirectionRight)
        assertFocused("home 0")
    }

    @Test
    fun `a section you come back to is as you left it`() {
        show()
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionLeft)
        assertFocused("home 3")
        toOther()
        tv.press(Key.DirectionRight)

        tv.press(Key.DirectionLeft, times = 2)
        tv.press(Key.DirectionUp)
        tv.press(Key.DirectionCenter)
        assertFocused("home 3")

        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter)
        assertFocused("other 0")
    }

    @Test
    fun `Back goes Home, then to its page, then out`() {
        show()
        tv.press(Key.DirectionDown)
        toOther()
        tv.press(Key.DirectionRight)

        tv.back()
        assertFocused("home 3")
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter)
        assertFocused("other 1")
        tv.back()

        homeUsesBack = true
        tv.compose.waitForIdle()
        tv.back()
        assertEquals(false, homeUsesBack)
        assertEquals(false, tv.left)
        tv.back()
        assertEquals(true, tv.left)
    }

    @Test
    fun `beside a page that takes the whole screen there is no rail, and Left does not open it`() {
        show()
        tv.press(Key.DirectionDown)
        tv.compose.onNodeWithTag("rail item 0").assertExists()

        tv.compose.runOnIdle { navController.navigate(WholeRoute) }
        assertFocused("whole 0")
        tv.compose.onNodeWithTag("rail item 0").assertDoesNotExist()
        tv.press(Key.DirectionLeft)
        assertFocused("whole 0")

        tv.restore()
        assertFocused("whole 0")
        tv.compose.onNodeWithTag("rail item 0").assertDoesNotExist()

        tv.back()
        assertFocused("home 3")
        tv.press(Key.DirectionLeft)
        assertFocused("rail item 0")
    }

    @Test
    fun `an app that had to stop comes back on its section`() {
        show()
        toOther()
        tv.press(Key.DirectionRight)

        tv.restore()

        assertFocused("other 1")
        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("rail item 1")
    }

    @Test
    fun `rows that arrive while the rail is open take the focus when it closes`() {
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        val loader = FeedLoader({ rows }, FakeConnection(), CoroutineScope(Dispatchers.Main.immediate))
        val feature = object : FeatureEntry {
            override val railEntry = home.railEntry

            override fun NavGraphBuilder.register(navController: NavController) {
                composable<HomeRoute> { FeedPage(loader, onOpen = {}) }
            }
        }
        val clock = tv.compose.mainClock
        clock.autoAdvance = false // While it waits the page turns for ever.
        tv.show { CathodeTheme { Shell(setOf(feature)) } }
        clock.advanceTimeBy(1_000)
        assertFocused("feed")
        tv.press(Key.DirectionLeft)
        clock.advanceTimeBy(1_000)

        rows.tryEmit(Samples.home)
        clock.advanceTimeBy(1_000)
        assertFocused("rail item 0")

        tv.press(Key.DirectionRight)
        clock.advanceTimeBy(1_000)
        assertFocused("card 0 0")
    }
}
