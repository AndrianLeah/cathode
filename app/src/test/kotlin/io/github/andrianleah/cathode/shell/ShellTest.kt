package io.github.andrianleah.cathode.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.toRoute
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.component.Choice
import io.github.andrianleah.cathode.core.designsystem.component.Question
import io.github.andrianleah.cathode.core.designsystem.theme.CathodeTheme
import io.github.andrianleah.cathode.core.designsystem.theme.WithLanguage
import io.github.andrianleah.cathode.core.feed.FeedLoader
import io.github.andrianleah.cathode.core.feed.FeedPage
import io.github.andrianleah.cathode.core.model.Account
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.model.Channel
import io.github.andrianleah.cathode.core.model.VideoRow
import io.github.andrianleah.cathode.core.navigation.AccountsCall
import io.github.andrianleah.cathode.core.navigation.AccountsRoute
import io.github.andrianleah.cathode.core.navigation.ChannelCall
import io.github.andrianleah.cathode.core.navigation.ChannelRoute
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.navigation.RailEntry
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.navigation.SearchRoute
import io.github.andrianleah.cathode.core.navigation.SettingsRoute
import io.github.andrianleah.cathode.core.navigation.SignInRoute
import io.github.andrianleah.cathode.core.navigation.StandsOver
import io.github.andrianleah.cathode.core.navigation.TakeFullScreen
import io.github.andrianleah.cathode.core.navigation.page
import io.github.andrianleah.cathode.core.testing.AccountSamples.livingRoom
import io.github.andrianleah.cathode.core.testing.AccountSamples.maya
import io.github.andrianleah.cathode.core.testing.CountedResources
import io.github.andrianleah.cathode.core.testing.FakeAccounts
import io.github.andrianleah.cathode.core.testing.FakeConnection
import io.github.andrianleah.cathode.core.testing.FakeScreen
import io.github.andrianleah.cathode.core.testing.Samples
import io.github.andrianleah.cathode.core.testing.TvRule
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class ShellTest {
    @get:Rule val tv = TvRule()

    @Serializable internal data object OtherRoute
    @Serializable internal data object WholeRoute

    /** Two rows of three boxes; it takes the focus where it left it, as every page does. */
    @Composable
    private fun Page(name: String) {
        viewModel { Load(name) }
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

    private val requesters = listOf("home", "other", "whole", "accounts", "settings", "search", "found", "one", "two")
        .associateWith { List(6) { FocusRequester() } }

    /** What a page has loaded, for as long as it is kept. */
    private inner class Load(private val page: String) : ViewModel() {
        init {
            loaded += page
        }

        override fun onCleared() {
            ended += page
        }
    }

    private val loaded = mutableListOf<String>()
    private val ended = mutableListOf<String>()

    private val accounts = FakeAccounts()
    private val language = MutableStateFlow(Locale.ENGLISH)
    private val searchKey = SearchKey()
    private val channelCall = ChannelCall()
    private val accountsCall = AccountsCall()
    private val shows = mutableListOf<String>()
    private var homeUsesBack by mutableStateOf(false)
    private var listsCome by mutableStateOf(false)
    private var listsBacks = 0
    private lateinit var navController: NavController

    private val home = object : FeatureEntry {
        override val railEntry = RailEntry(HomeRoute, android.R.string.ok, R.drawable.symbol_home, R.drawable.symbol_home_filled, 2)

        override fun NavGraphBuilder.register(navController: NavController) {
            page<HomeRoute> {
                Page("home")
                BackHandler(homeUsesBack) { homeUsesBack = false }
                if (listsCome) BackHandler { listsBacks++ }
            }
        }
    }
    private val other = object : FeatureEntry {
        override val railEntry =
            RailEntry(OtherRoute, android.R.string.cancel, R.drawable.symbol_live_tv, R.drawable.symbol_live_tv_filled, 4)

        override fun NavGraphBuilder.register(navController: NavController) {
            page<OtherRoute> { Page("other") }
        }
    }
    private val whole = object : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            this@ShellTest.navController = navController
            page<WholeRoute> {
                Page("whole")
                TakeFullScreen()
            }
        }
    }

    private val account = object : FeatureEntry {
        override val railEntry =
            RailEntry(AccountsRoute, android.R.string.copy, R.drawable.symbol_person_add, R.drawable.symbol_person_add, 0)

        override fun NavGraphBuilder.register(navController: NavController) {
            this@ShellTest.navController = navController
            page<AccountsRoute> { Page("accounts") }
            page<SignInRoute> {
                Page("whole")
                TakeFullScreen()
            }
        }
    }

    private val settings = object : FeatureEntry {
        override val railEntry =
            RailEntry(SettingsRoute, android.R.string.cut, R.drawable.symbol_settings, R.drawable.symbol_settings_filled, 5)

        override fun NavGraphBuilder.register(navController: NavController) {
            page<SettingsRoute> { Page("settings") }
        }
    }

    private val search = object : FeatureEntry {
        override val railEntry = RailEntry(SearchRoute, android.R.string.paste, R.drawable.symbol_search, R.drawable.symbol_search, 1)

        override fun NavGraphBuilder.register(navController: NavController) {
            this@ShellTest.navController = navController
            page<SearchRoute> { Page("search") }
            page<WholeRoute> { Page("found") }
        }
    }

    private val channel = object : FeatureEntry {
        override fun NavGraphBuilder.register(navController: NavController) {
            this@ShellTest.navController = navController
            page<ChannelRoute> { Page(rememberSaveable { navController.currentBackStackEntry!!.toRoute<ChannelRoute>().id }) }
        }
    }

    private fun show(vararg features: FeatureEntry = arrayOf(other, home, whole)) = tv.show {
        val speaks by language.collectAsState()
        CathodeTheme { WithLanguage(speaks) { Shell(features.toSet(), accounts, language, searchKey, channelCall, accountsCall, shows::add) } }
    }

    /** Home at its fourth box, then the other page at its second, each as it was left. */
    private fun showBothMoved() {
        show(other, home, account)
        tv.press(Key.DirectionDown)
        choose(2)
        assertFocused("other 0")
        tv.press(Key.DirectionRight)
    }

    /** Opens the rail from a page's first column or its second, and goes to its item at [index]. */
    private fun choose(index: Int) {
        tv.press(Key.DirectionLeft)
        if (tv.compose.onAllNodes(isFocused() and hasAnyAncestor(hasTestTag("rail"))).fetchSemanticsNodes().isEmpty()) {
            tv.press(Key.DirectionLeft)
        }
        tv.press(Key.DirectionUp, times = 2)
        tv.press(Key.DirectionDown, times = index)
        tv.press(Key.DirectionCenter)
    }

    private fun change(what: (AccountsState.Known) -> AccountsState.Known) =
        tv.compose.runOnIdle { accounts.state.update { what(it as AccountsState.Known) } }

    private fun signedIn(vararg all: Account) = change { AccountsState.Known(all.toList(), all.first()) }

    private fun assertFocused(tag: String) = tv.compose.onNodeWithTag(tag).assertIsFocused().let { }

    private fun toOther() {
        tv.press(Key.DirectionLeft)
        tv.press(Key.DirectionDown)
        tv.press(Key.DirectionCenter)
        assertFocused("other 0")
    }

    private fun call(id: String) {
        tv.compose.runOnIdle { channelCall.call(Channel(id, id, "", null)) }
        tv.compose.waitForIdle()
    }

    /** The channels whose pages are open, the one that shows last. */
    private fun open() = tv.compose.runOnIdle {
        navController.currentBackStack.value.filter { it.destination.hasRoute<ChannelRoute>() }.map { it.toRoute<ChannelRoute>().id }
    }

    @Test
    fun `a channel asked for from the player opens over the page the video was opened from, and Back leads there`() {
        show(other, home, channel)
        toOther()
        tv.press(Key.DirectionRight)

        call("one")
        assertEquals(listOf("one"), open())
        assertFocused("one 0")

        tv.back()
        assertFocused("other 1")
        assertEquals(emptyList(), open())
    }

    @Test
    fun `the page that already shows is not opened again, another channel's is`() {
        show(other, home, channel)
        call("one")
        tv.press(Key.DirectionRight)

        call("one")
        assertEquals(listOf("one"), open())
        assertFocused("one 1")

        call("two")
        assertEquals(listOf("one", "two"), open())
        tv.back()
        assertFocused("one 1")
    }

    @Test
    fun `it says which page shows, never whose, and again when it is back from under the player`() {
        tv.show {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                CathodeTheme { Shell(setOf(other, home, channel), accounts, language, searchKey, channelCall, accountsCall, shows::add) }
            }
        }
        call("one")
        assertEquals(listOf("Home", "Channel"), shows)
        tv.compose.runOnIdle { screen.leave() }
        tv.compose.runOnIdle { screen.comeBack() }
        tv.compose.waitForIdle()
        assertEquals(listOf("Home", "Channel", "Channel"), shows)
    }

    @Test
    fun `one asked for while Android had stopped the pages opens as they come back`() {
        channelCall.call(Channel("one", "one", "", null))
        show(other, home, channel)

        assertEquals(listOf("one"), open())
        assertEquals(null, channelCall.waiting.value)
        tv.back()
        assertFocused("home 0")
    }

    @Test
    fun `what the pages draw later is drawn once as the app starts`() {
        val clock = tv.compose.mainClock
        clock.autoAdvance = false
        show()
        clock.advanceTimeBy(500)
        assertEquals(1, tv.placed(hasTestTag("drawn ahead")).size)
        assertFocused("home 0")
    }

    @Test
    fun `a page comes out of the black, and the one before is gone at once`() {
        val pages = object : FeatureEntry {
            override val railEntry = home.railEntry

            override fun NavGraphBuilder.register(navController: NavController) {
                this@ShellTest.navController = navController
                page<HomeRoute> { Box(Modifier.fillMaxSize().background(Color.Red)) }
                page<OtherRoute> { Box(Modifier.fillMaxSize().background(Color.Blue)) }
            }
        }
        show(pages)
        val middle = Offset(960f, 540f)
        assertEquals(Color.Red, tv.colorAt(middle))

        tv.compose.mainClock.autoAdvance = false
        tv.compose.runOnIdle { navController.navigate(OtherRoute) }
        val seen = List(40) { tv.compose.mainClock.advanceTimeByFrame().run { tv.colorAt(middle) } }.dropWhile { it == Color.Red }
        assertEquals(setOf(0f), seen.map { it.red }.toSet())
        assertTrue(seen.first().blue < 0.1f, "${seen.first()}")
        assertEquals(seen.map { it.blue }.sorted(), seen.map { it.blue })
        assertEquals(Color.Blue, seen.last())
    }

    @Test
    fun `the rail opens and closes with no item made again but the one with the focus, and nothing read again`() {
        lateinit var resources: CountedResources
        tv.show {
            CathodeTheme {
                WithLanguage(Locale.ENGLISH) {
                    resources = LocalResources.current.let { remember { CountedResources(it) } }
                    CompositionLocalProvider(LocalResources provides resources) {
                        Shell(setOf(other, home, whole, account), accounts, language, searchKey, channelCall, accountsCall, shows::add)
                    }
                }
            }
        }
        tv.compose.waitForIdle()
        val before = resources.read
        assertTrue(before > 0)

        fun made(what: String) = listOf(Key.DirectionLeft, Key.DirectionRight).map { key ->
            tv.composed(what) {
                tv.press(key)
                tv.compose.waitForIdle()
            }
        }
        assertEquals(listOf(1, 1), made("Item"))
        assertEquals(listOf(0, 0), made("Shell"))
        assertEquals(before, resources.read)
    }

    /** How often the window is asked for anything by two steps in a page, the rail that opens, a step in it, and back. */
    private fun askedOfWindow(): Int {
        show()
        val before = tv.askedIntoView
        listOf(Key.DirectionDown, Key.DirectionUp, Key.DirectionLeft).forEach { tv.press(it) }
        assertFocused("rail item 0")
        tv.press(Key.DirectionDown)
        assertFocused("rail item 1")
        tv.press(Key.DirectionRight)
        assertFocused("home 0")
        return tv.askedIntoView - before
    }

    @Test
    fun `wherever the focus goes nothing is asked of the window, whose manager the app would wait for`() =
        assertEquals(0, askedOfWindow())

    @Test
    fun `but with a magnifier on, which follows the focus by that`() {
        tv.turnOnService(magnifies = true)
        assertEquals(5, askedOfWindow())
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
    fun `it does so also when what uses Back arrives on the page under the open rail`() {
        show()
        tv.press(Key.DirectionLeft)
        assertFocused("rail item 0")
        tv.compose.runOnIdle { listsCome = true }
        tv.compose.waitForIdle()

        tv.back()
        assertFocused("home 0")
        assertEquals(0, listsBacks)
        tv.back()
        assertEquals(1, listsBacks)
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
    fun `with nobody signed in the rail begins with the sign-in, which leads back to where it was opened`() {
        show(other, home, account)
        tv.press(Key.DirectionDown)
        choose(0)
        assertFocused("whole 0")
        tv.compose.onNodeWithTag("rail item 0").assertDoesNotExist()

        tv.back()
        assertFocused("home 3")
        tv.press(Key.DirectionLeft)
        assertFocused("rail item 1")
        tv.compose.onNodeWithContentDescription("Copy").assertExists()
    }

    @Test
    fun `signed in it begins with your name, which leads to Accounts, and Back from there goes Home`() {
        signedIn(maya)
        show(other, home, account)
        choose(0)
        assertFocused("accounts 0")
        tv.press(Key.DirectionLeft)
        assertFocused("rail item 0")
        tv.compose.onNodeWithTag("rail item 0").assertIsSelected().assertContentDescriptionEquals("Maya")
        listOf(1, 2).forEach { tv.compose.onNodeWithTag("rail item $it").assertIsNotSelected() }

        tv.press(Key.DirectionRight)
        tv.back()
        assertFocused("home 0")
    }

    @Test
    fun `another account shows Home, and starts every page again as it shows`() {
        signedIn(maya, livingRoom)
        showBothMoved()
        choose(0)
        assertFocused("accounts 0")
        assertEquals(listOf("home", "other", "accounts"), loaded)
        assertEquals(emptyList(), ended)

        change { it.copy(current = livingRoom) }

        assertFocused("home 0")
        assertEquals(setOf("home", "other", "accounts"), ended.toSet())
        assertEquals(listOf("home", "other", "accounts", "home"), loaded)
        choose(2)
        assertFocused("other 0")
        assertEquals("other", loaded.last())
        assertEquals(3, ended.size)
    }

    @Test
    fun `whoever signs in is back where they were, on a page that is new`() {
        showBothMoved()
        choose(0)
        assertFocused("whole 0")

        tv.compose.runOnIdle { accounts.finish(maya) }

        assertFocused("other 0")
        tv.compose.onNodeWithTag("rail item 0").assertExists()
        assertEquals(2, loaded.count { it == "other" })
        tv.back()
        assertFocused("home 0")
        assertEquals(2, loaded.count { it == "home" })
    }

    @Test
    fun `an account added from Accounts shows its Home`() {
        signedIn(maya)
        show(other, home, account)
        choose(0)
        tv.compose.runOnIdle { navController.navigate(SignInRoute) }
        assertFocused("whole 0")

        tv.compose.runOnIdle { accounts.finish(livingRoom) }

        assertFocused("home 0")
        assertEquals(2, loaded.count { it == "home" })
    }

    @Test
    fun `an account that is removed leaves you on Accounts, unless it was the last`() {
        signedIn(maya, livingRoom)
        show(other, home, account)
        choose(0)
        tv.press(Key.DirectionRight)

        change { AccountsState.Known(listOf(livingRoom), livingRoom) }
        assertFocused("accounts 1")
        assertEquals(listOf("home", "accounts"), loaded)

        change { AccountsState.Known(emptyList(), null) }
        assertFocused("home 0")
        assertEquals(setOf("home", "accounts"), ended.toSet())
        assertEquals(listOf("home", "accounts", "home"), loaded)
    }

    @Test
    fun `nothing starts again for a new name, nor when it is only now known who is signed in`() {
        accounts.state.value = AccountsState.Reading
        show(other, home, account)
        tv.press(Key.DirectionDown)
        tv.compose.runOnIdle { accounts.state.value = AccountsState.Known(listOf(maya), maya) }
        assertFocused("home 3")

        val renamed = maya.copy(name = "Maya R.", pictureUrl = "https://service.example/maya.jpg")
        signedIn(renamed)
        change { it.copy(expired = true) }
        assertFocused("home 3")
        assertEquals(listOf("home"), loaded)
        tv.press(Key.DirectionLeft)
        tv.compose.onNodeWithTag("rail item 0").assertContentDescriptionEquals("Maya R.")
    }

    @Test
    fun `signing in again, once the service no longer took it, starts the pages again`() {
        accounts.state.value = AccountsState.Known(listOf(maya), maya, expired = true)
        showBothMoved()

        change { it.copy(expired = false) }

        assertFocused("other 0")
        assertEquals(listOf("home", "other", "other"), loaded)
    }

    private fun speak(tag: String) {
        tv.compose.runOnIdle { language.value = Locale.forLanguageTag(tag) }
        tv.compose.waitForIdle()
    }

    /** On Settings at its second box, after Home. */
    private fun showSettings() {
        show(home, account, settings)
        choose(2)
        assertFocused("settings 0")
        tv.press(Key.DirectionRight)
    }

    @Test
    fun `another language leaves Settings as it is, and Home is asked for again when it next shows`() {
        showSettings()
        val clock = tv.compose.mainClock
        clock.autoAdvance = false
        tv.compose.runOnUiThread { language.value = Locale.ITALIAN }
        val middle = Offset(300f, 100f)
        val seen = List(30) { clock.advanceTimeByFrame().run { tv.placed(hasTestTag("settings 1")).size to tv.colorAt(middle) } }
        assertEquals(1, seen.distinct().size, "$seen")
        clock.autoAdvance = true

        assertFocused("settings 1")
        assertEquals(listOf("home", "settings"), loaded)
        tv.back()
        assertFocused("home 0")
        assertEquals(listOf("home", "settings", "home"), loaded)
        assertEquals(listOf("home"), ended)
    }

    @Test
    fun `the rail speaks it at once`() {
        showSettings()
        tv.press(Key.DirectionLeft, times = 2)
        tv.compose.onNodeWithTag("rail item 2").assertContentDescriptionEquals("Cut")

        speak("it")

        tv.compose.onNodeWithTag("rail item 2").assertContentDescriptionEquals("Taglia").assertIsFocused()
    }

    @Test
    fun `another language with Home there has it asked for again at once`() {
        show(home, account, settings)
        tv.press(Key.DirectionDown)

        speak("it")
        assertFocused("home 0")
        assertEquals(listOf("home", "home"), loaded)

        speak("it")
        assertEquals(2, loaded.size)
    }

    @Test
    fun `one that came while Android had stopped the app starts the pages again, and no other coming back does`() {
        show(other, home)
        toOther()
        tv.press(Key.DirectionRight)
        tv.restore()
        assertFocused("other 1")
        val times = loaded.count { it == "other" }

        language.value = Locale.ITALIAN
        tv.restore()

        assertFocused("other 0")
        assertEquals(times + 1, loaded.count { it == "other" })
    }

    @Test
    fun `another account with another language has its Home asked for once`() {
        signedIn(maya, livingRoom)
        show(home, account, settings)
        choose(0)
        assertFocused("accounts 0")

        tv.compose.runOnIdle {
            language.value = Locale.ITALIAN
            accounts.state.value = AccountsState.Known(listOf(maya, livingRoom), livingRoom)
        }

        assertFocused("home 0")
        assertEquals(listOf("home", "accounts", "home"), loaded)
    }

    @Test
    fun `whoever signs in with another language is back where they were, on a page asked for once`() {
        showBothMoved()
        choose(0)
        assertFocused("whole 0")

        tv.compose.runOnIdle {
            language.value = Locale.ITALIAN
            accounts.finish(maya)
        }

        assertFocused("other 0")
        assertEquals(2, loaded.count { it == "other" })
    }

    private fun callAccounts(times: Int = 1) {
        tv.compose.runOnIdle { repeat(times) { accountsCall.call() } }
        tv.compose.waitForIdle()
    }

    @Test
    fun `Accounts asked for from Settings is the avatar's, and Back leads to Settings as it was left`() {
        signedIn(maya, livingRoom)
        showSettings()
        callAccounts()
        assertFocused("accounts 0")
        tv.press(Key.DirectionLeft)
        tv.compose.onNodeWithTag("rail item 0").assertIsFocused()
        tv.press(Key.DirectionRight)

        tv.back()
        assertFocused("settings 1")
        tv.back()
        assertFocused("home 0")
    }

    @Test
    fun `Back does so also when the app had to stop in Accounts`() {
        signedIn(maya, livingRoom)
        showSettings()
        callAccounts()
        tv.restore()
        assertFocused("accounts 0")
        tv.back()
        assertFocused("settings 1")
    }

    @Test
    fun `whoever has gone elsewhere from there comes back from Accounts to Home`() {
        signedIn(maya, livingRoom)
        showSettings()
        callAccounts()
        choose(1)
        assertFocused("home 0")
        choose(0)
        assertFocused("accounts 0")
        tv.back()
        assertFocused("home 0")
    }

    @Test
    fun `another account chosen in Accounts opened from Settings shows Home, and Back leaves it`() {
        signedIn(maya, livingRoom)
        showSettings()
        callAccounts()
        change { it.copy(current = livingRoom) }
        assertFocused("home 0")
        tv.back()
        assertTrue(tv.left)
    }

    @Test
    fun `with nobody signed in it opens Sign in, once, which leads back to Settings`() {
        showSettings()
        callAccounts(times = 2)
        callAccounts()
        assertFocused("whole 0")
        tv.back()
        assertFocused("settings 1")
    }

    @Test
    fun `asked for while it is still being read who is signed in, nothing opens, nor later`() {
        accounts.state.value = AccountsState.Reading
        showSettings()
        callAccounts()
        assertFocused("settings 1")
        tv.compose.runOnIdle { accounts.state.value = AccountsState.Known(listOf(maya), maya) }
        assertFocused("settings 1")
    }

    @Test
    fun `the search key shows Search from any page, which is told once`() {
        show(other, home, search)
        toOther()
        tv.press(Key.Search)
        assertFocused("search 0")
        assertEquals(listOf(true, false), List(2) { searchKey.take() })
        tv.back()
        assertFocused("home 0")
    }

    @Test
    fun `it does so from a page opened in Search, which it ends, and from the rail`() {
        show(other, home, search)
        tv.press(Key.Search)
        tv.press(Key.DirectionRight)
        tv.compose.runOnIdle { navController.navigate(WholeRoute) }
        assertFocused("found 0")
        tv.press(Key.Search)
        assertFocused("search 1")
        assertEquals(listOf("found"), ended)

        tv.press(Key.DirectionLeft, times = 2)
        tv.compose.onNodeWithTag("rail item 0").assertIsFocused()
        tv.press(Key.Search)
        assertFocused("search 0")
    }

    @Test
    fun `held down it is pressed once`() {
        show(other, home, search)
        tv.hold(Key.Search, 1_500)
        assertEquals(listOf(true, false), List(2) { searchKey.take() })
    }

    @Test
    fun `rows that arrive while the rail is open take the focus when it closes`() {
        val rows = MutableSharedFlow<List<VideoRow>>(extraBufferCapacity = 1)
        val loader = FeedLoader({ rows }, FakeConnection(), CoroutineScope(Dispatchers.Main.immediate))
        val feature = object : FeatureEntry {
            override val railEntry = home.railEntry

            override fun NavGraphBuilder.register(navController: NavController) {
                page<HomeRoute> { FeedPage(loader, onOpen = {}) }
            }
        }
        val clock = tv.compose.mainClock
        clock.autoAdvance = false // While it waits the page turns for ever.
        tv.show { CathodeTheme { Shell(setOf(feature), accounts, language, searchKey, channelCall, accountsCall, shows::add) } }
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

    private var asks by mutableStateOf(false)
    private val answers = mutableListOf<String>()
    private lateinit var quiet: Quiet
    private val screen = FakeScreen()

    /** Has something to ask over every page. */
    private val asking = object : FeatureEntry {
        @Composable
        override fun Over() {
            quiet = LocalQuiet.current
            StandsOver(asks) {
                Question("Now?", "", Choice("Yes") { answers += "yes" }, Choice("No") { answers += "no" }, onDismiss = { answers += "back" })
            }
        }
    }

    private fun ask(now: Boolean) {
        tv.compose.runOnIdle { asks = now }
        tv.compose.waitForIdle()
    }

    private fun assertAnswer(answer: String) = tv.compose.onNodeWithText(answer).assertIsFocused().let { }

    @Test
    fun `what a feature asks stands over the page, which gets no key, and the focus goes back where it was`() {
        show(other, home, search, asking)
        homeUsesBack = true
        tv.press(Key.DirectionRight)
        ask(true)
        assertAnswer("Yes")

        listOf(Key.DirectionLeft, Key.DirectionUp, Key.DirectionDown, Key.DirectionRight, Key.DirectionRight).forEach { tv.press(it) }
        assertAnswer("No")
        tv.press(Key.DirectionCenter)
        tv.back()
        assertEquals(listOf("no", "back"), answers)
        assertTrue(homeUsesBack)
        tv.press(Key.Search)
        assertEquals(false, searchKey.take())
        assertAnswer("No")

        ask(false)
        assertFocused("home 1")
        tv.press(Key.DirectionRight)
        assertFocused("home 2")
    }

    @Test
    fun `a rail that is open stays open under it, with the focus on the same item after it`() {
        show(other, home, asking)
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionLeft, times = 2)
        tv.press(Key.DirectionDown)
        assertFocused("rail item 1")

        val made = tv.composed("Rail") { // Which opening and closing do.
            ask(true)
            assertAnswer("Yes")
            tv.press(Key.DirectionRight)
            assertAnswer("No")
            tv.back()
            ask(false)
        }
        assertEquals(0, made)
        assertEquals(listOf("back"), answers)
        assertFocused("rail item 1") // Its items take the focus only while it is open.
        assertEquals(1, tv.composed("Rail") { tv.press(Key.DirectionRight) })
        assertFocused("home 0")
    }

    @Test
    fun `a page that opens under it has the focus after it`() {
        show(other, home, channel, asking)
        ask(true)
        call("one")
        assertEquals(listOf("one"), open())
        assertAnswer("Yes")

        ask(false)
        assertFocused("one 0")
        tv.back()
        assertFocused("home 0")
    }

    @Test
    fun `neither a key, nor a quiet moment, nor what is asked then makes a page or the shell again`() {
        show(other, home, asking)
        val made = mutableListOf<Int>()
        for (what in listOf("Shell", "Page", "Rail")) {
            made += tv.composed(what) {
                tv.press(Key.DirectionRight)
                tv.compose.mainClock.advanceTimeBy(2_100)
                assertEquals(true, quiet.now.value)
                ask(true)
                ask(false)
                tv.press(Key.DirectionLeft)
                assertEquals(false, quiet.now.value)
            }
        }
        assertEquals(listOf(0, 0, 0), made)
    }

    /** The app on a [screen] that something else can cover. */
    private fun showOnScreen() = tv.show {
        CathodeTheme {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                Shell(setOf(other, home, asking), accounts, language, searchKey, channelCall, accountsCall, shows::add)
            }
        }
    }

    @Test
    fun `Back is its own also after the TV's settings, or Android's question, had covered the app`() {
        showOnScreen()
        homeUsesBack = true
        tv.press(Key.DirectionRight)
        tv.press(Key.DirectionLeft, times = 2)
        assertFocused("rail item 0")
        ask(true)
        tv.compose.runOnIdle { screen.leave() }
        tv.compose.waitForIdle()
        tv.compose.runOnIdle { screen.comeBack() }
        tv.compose.waitForIdle()

        tv.back()
        assertEquals(listOf("back"), answers)
        assertTrue(homeUsesBack)
        ask(false)
        assertFocused("rail item 0")
        tv.back()
        assertFocused("home 0")
        assertTrue(homeUsesBack)
    }

    @Test
    fun `a quiet moment is counted from the last key on any page, and not while the player is in front`() {
        showOnScreen()
        fun after(ms: Long): Boolean {
            tv.compose.waitForIdle()
            tv.compose.mainClock.advanceTimeBy(ms)
            return tv.compose.runOnIdle { quiet.now.value }
        }
        tv.press(Key.DirectionRight)
        assertEquals(false, after(1_800))
        tv.press(Key.DirectionUp) // Nothing uses it.
        assertEquals(false, after(1_800))
        assertEquals(true, after(300))

        tv.compose.runOnIdle { screen.leave() }
        assertEquals(false, after(5_000))
        tv.compose.runOnIdle { screen.comeBack() }
        assertEquals(false, after(1_800))
        assertEquals(true, after(300))
    }
}
