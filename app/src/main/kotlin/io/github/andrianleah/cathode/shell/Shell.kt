package io.github.andrianleah.cathode.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.cathode.core.designsystem.component.BackBeforeAll
import io.github.andrianleah.cathode.core.designsystem.component.DrawnAhead
import io.github.andrianleah.cathode.core.designsystem.component.Rail
import io.github.andrianleah.cathode.core.designsystem.component.RailItem
import io.github.andrianleah.cathode.core.designsystem.component.RailPerson
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.component.showsTheFocus
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.model.Accounts
import io.github.andrianleah.cathode.core.model.AccountsState
import io.github.andrianleah.cathode.core.navigation.AccountsCall
import io.github.andrianleah.cathode.core.navigation.AccountsRoute
import io.github.andrianleah.cathode.core.navigation.ChannelCall
import io.github.andrianleah.cathode.core.navigation.FeatureEntry
import io.github.andrianleah.cathode.core.navigation.FullScreen
import io.github.andrianleah.cathode.core.navigation.HomeRoute
import io.github.andrianleah.cathode.core.navigation.LocalFullScreen
import io.github.andrianleah.cathode.core.navigation.LocalOverPages
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import io.github.andrianleah.cathode.core.navigation.OverPages
import io.github.andrianleah.cathode.core.navigation.Quiet
import io.github.andrianleah.cathode.core.navigation.SearchKey
import io.github.andrianleah.cathode.core.navigation.SignInRoute
import io.github.andrianleah.cathode.core.navigation.show
import io.github.andrianleah.cathode.core.navigation.under
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import java.util.Locale

/**
 * The app: its features' pages, and the rail over them. Pages know nothing of the rail: it opens on a Left that nothing
 * in the page used, and gives the focus back where it was. Nor do they know who is signed in, which its first item says,
 * nor of another [language] than the one they asked the service in: when either changes they start again. On any of them
 * [searchKey] shows Search, which then listens, [channelCall] the page of the channel that was asked for from the player,
 * and [accountsCall] Accounts, for a page that leads there. What a feature has to ask stands over all of it. [onPage] hears
 * which page shows, by its kind alone, also as the pages come back from under the player.
 */
@Composable
fun Shell(
    features: Set<FeatureEntry>,
    accounts: Accounts,
    language: StateFlow<Locale>,
    searchKey: SearchKey,
    channelCall: ChannelCall,
    accountsCall: AccountsCall,
    onPage: (String) -> Unit,
) {
    val navController = rememberNavController()
    val rail = rememberRailState(
        remember(features) { features.mapNotNull { it.railEntry }.sortedBy { it.order } }, navController, language,
    )
    val fullScreen = remember { FullScreen() }
    val quiet = remember { Quiet() }
    val over = remember { OverPages() }
    val signedIn by accounts.state.collectAsStateWithLifecycle()
    val account = (signedIn as? AccountsState.Known)?.current
    LaunchedEffect(rail, accounts, language) { rail.follow(accounts.state, language) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, navController, channelCall) {
        // Not before the pages are back from under the player.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            channelCall.waiting.filterNotNull().collect { channelCall.take()?.let(navController::show) }
        }
    }
    LaunchedEffect(lifecycle, quiet) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { quiet.count() } }
    LaunchedEffect(lifecycle, navController, onPage) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            navController.currentBackStackEntryFlow.collect { onPage(it.destination.kind) }
        }
    }
    // One that comes while it is still being read who is signed in leads nowhere.
    LaunchedEffect(rail, accounts, accountsCall) {
        accountsCall.waiting.collect {
            val known = accounts.state.value as? AccountsState.Known
            if (accountsCall.take() && known != null) if (known.current == null) navController.signIn() else rail.goAccounts()
        }
    }
    val page = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val close: () -> Unit = {
        rail.open = false
        page.requestFocus()
    }

    // Before the pages, so that theirs come first.
    BackHandler(enabled = !rail.atHome) { rail.goBack() }
    Box(
        Modifier
            .fillMaxSize()
            .background(SysColor.background)
            .showsTheFocus()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) quiet.pressed()
                false
            }
            .onKeyEvent { event ->
                event.isPress(Key.Search).also { search ->
                    if (search && !event.isRepeated && !over.stands) {
                        close()
                        rail.goSearch()
                        searchKey.press()
                    }
                }
            },
    ) {
        DrawnAhead()
        CompositionLocalProvider(LocalFullScreen provides fullScreen, LocalQuiet provides quiet, LocalOverPages provides over) {
            Box(Modifier.fillMaxSize().under(over)) {
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier
                        .onKeyEvent { event ->
                            val left = event.isPress(Key.DirectionLeft)
                            if (left && !focus.moveFocus(FocusDirection.Left) && !event.isRepeated && !fullScreen.taken) rail.open = true
                            left
                        }
                        .focusRequester(page)
                        .focusProperties { onEnter = { if (rail.open) cancelFocusChange() } }
                        .focusGroup()
                        .focusRestorer() // On a group of its own: it has its own onEnter.
                        .focusGroup(),
                ) {
                    features.forEach { feature -> with(feature) { register(navController) } }
                }
                AnimatedVisibility(!fullScreen.taken, enter = fadeIn(Springs.defaultEffects()), exit = fadeOut(Springs.defaultEffects())) {
                    val resources = LocalResources.current
                    val items = remember(rail, account, resources) {
                        rail.sections.map { entry ->
                            val person = account?.takeIf { entry.route == AccountsRoute }
                            val picture = person?.let { RailPerson(it.pictureUrl) }
                            RailItem(person?.name ?: resources.getString(entry.label), entry.icon, entry.iconFilled, picture)
                        }
                    }
                    Rail(
                        items = items,
                        selected = rail.sections.indexOf(rail.section),
                        open = rail.open,
                        onSelect = { index ->
                            close()
                            val to = rail.sections[index]
                            if (to.route == AccountsRoute && account == null) navController.signIn() else rail.go(to)
                        },
                        modifier = Modifier.onKeyEvent { event ->
                            event.isPress(Key.DirectionRight).also { right -> if (right) close() }
                        },
                    )
                }
            }
            BackCloses(rail, close)
            features.forEach { it.Over() } // Last, so that Back is theirs first.
        }
    }
}

/** "Channel" for `ChannelRoute`, whatever it was opened with. */
private val NavDestination.kind
    get() = route.orEmpty().substringBefore('/').substringBefore('?').substringAfterLast('.').removeSuffix("Route")

/**
 * While the [rail] is open. On its own: what reads whether the rail is open is made again as it opens, and that frame has
 * enough to do.
 */
@Composable
private fun BackCloses(rail: RailState, close: () -> Unit) {
    if (rail.open) BackBeforeAll(close)
}

private fun NavController.signIn() = navigate(SignInRoute) { launchSingleTop = true }

private fun KeyEvent.isPress(wanted: Key) = type == KeyEventType.KeyDown && key == wanted
