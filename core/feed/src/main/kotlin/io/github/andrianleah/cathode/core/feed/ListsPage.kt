package io.github.andrianleah.cathode.core.feed

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ReportDrawnWhen
import androidx.annotation.DrawableRes
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.ColumnRow
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.designsystem.component.RowPicture
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Video
import io.github.andrianleah.cathode.core.model.VideoList
import io.github.andrianleah.cathode.core.model.VideoRow
import kotlinx.coroutines.delay
import kotlin.math.floor

/** How a list stands in the column, and what stands in place of its videos when it has [empty] none. */
data class ListLook(val name: String, val picture: RowPicture, val empty: EmptyText)

/** What a page says when it has nothing to show, and what its button does about it, if there is one. */
data class EmptyText(
    val title: String, val body: String, @param:DrawableRes val icon: Int, val action: String? = null, val onAction: () -> Unit = {},
)

/** How long the focus rests on a list before its videos are asked for: those only passed by are not. */
private const val REST_MS = 300L

/** As many names as show at once in the column, and how many come with each frame. */
private const val NAMES_ON_SCREEN = 12
private const val NAMES_AT_ONCE = 3

/**
 * A page of [lists] in a column, and beside it the videos of the one you are on. It opens among the videos of the first;
 * each list keeps its place, and waits, fails or is empty by itself. A page may divide a list's videos in [sections].
 * Once the lists are there, or it is known why not, the page says that it shows, as a page of a feed does.
 */
@Composable
fun ListsPage(
    lists: ListsLoader,
    look: @Composable (VideoList) -> ListLook,
    onOpen: (Video) -> Unit,
    sections: (VideoList, VideoRow) -> List<VideoRow> = { _, row -> listOf(row) },
) {
    LifecycleEventEffect(Lifecycle.Event.ON_START) { lists.onShown() }
    val shown by lists.state.collectAsStateWithLifecycle()
    ReportDrawnWhen { shown != ListsState.Loading }
    val hasFocus = remember { mutableStateOf(true) }
    InTurn(shown, hasFocus = hasFocus) { now, takesFocus ->
        when (now) {
            ListsState.Loading -> Waiting(takesFocus)
            ListsState.Offline -> CouldNotRead(offline = true, lists::reload, takesFocus)
            ListsState.Error -> CouldNotRead(offline = false, lists::reload, takesFocus)
            is ListsState.Lists -> SideBySide(now.all, lists, hasFocus, look, onOpen, sections)
        }
    }
}

/** The column and the videos beside it, with the focus on one of the two as long as the page has it. */
@Composable
private fun SideBySide(
    all: List<VideoList>,
    lists: ListsLoader,
    hasFocus: State<Boolean>,
    look: @Composable (VideoList) -> ListLook,
    onOpen: (Video) -> Unit,
    sections: (VideoList, VideoRow) -> List<VideoRow>,
) {
    val place = rememberListsPlace(all)
    LaunchedEffect(place) { if (hasFocus.value && !place.among) place.toList() }
    val toVideos: () -> Unit = {
        // An empty list may only have failed to answer: it is asked for again.
        val feed = lists.feed(all.first { it.id == place.on })
        val again = feed.state.value == FeedState.Empty
        if (again) feed.reload()
        place.toVideos(again)
    }

    BackHandler(enabled = place.among) { place.toList() }
    Box(
        Modifier
            .fillMaxSize()
            .onKeyEvent { event ->
                val moves = when (event.key) {
                    Key.DirectionLeft -> place.among
                    Key.DirectionRight -> !place.among
                    else -> false
                }
                // A held key stops at the edge between the two.
                if (moves && event.type == KeyEventType.KeyDown && !event.isRepeated) if (place.among) place.toList() else toVideos()
                moves
            }
            .focusProperties {
                // As the videos come in the place of what had the focus, Android itself finds it a new one, before there is a
                // card to take it: it would be the first list. The card takes it as it comes.
                onEnter = { if (!place.requestFocus()) cancelFocusChange() }
            }
            .focusGroup(),
    ) {
        Column(all, place, look, toVideos)
        val list = all.first { it.id == place.shown }
        rememberSaveableStateHolder().SaveableStateProvider(list.id) {
            key(place.turn) {
                val takesFocus = remember { Snapshot.withoutReadObservation { mutableStateOf(place.among && hasFocus.value) } }
                Videos(list, lists, place, takesFocus, look(list).empty, onOpen) { sections(list, it) }
            }
        }
    }
}

@Composable
private fun Column(all: List<VideoList>, place: ListsPlace, look: @Composable (VideoList) -> ListLook, onChoose: () -> Unit) {
    // A held key waits on the first row it comes to, before it goes on: that is no rest.
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(place.on, held) {
        if (held) return@LaunchedEffect
        delay(REST_MS)
        place.rest()
    }
    val top = with(LocalDensity.current) { Space.pageTop.toPx() }
    val turns = rememberTurns(first = all.indexOfFirst { it.id == place.on }, NAMES_AT_ONCE, NAMES_ON_SCREEN)
    CompositionLocalProvider(LocalBringIntoViewSpec provides remember(top) { OneBeyond(top) }) {
        LazyColumn(
            Modifier
                .padding(start = Space.pageStart)
                .width(Size.column)
                .fillMaxHeight()
                .onPreviewKeyEvent { event ->
                    held = event.type == KeyEventType.KeyDown
                    false
                }
                .arrowsStay(),
            contentPadding = PaddingValues(vertical = Space.pageTop),
            cacheWindow = ROWS_READY,
        ) {
            items(all.size, key = { all[it].id }) { index ->
                val list = all[index]
                val chosen by remember(place) { derivedStateOf { place.among && place.on == list.id } }
                val awaited by remember(place) { derivedStateOf { place.owed && place.on == list.id } }
                turns.Item(index, room = Modifier.size(Size.column, Size.listRow)) {
                    val shown = look(list)
                    ColumnRow(
                        shown.name, shown.picture, list.hasNew, chosen, onChoose,
                        Modifier.testTag("list $index").focusOnce(awaited, place.row(list.id)) { place.onFocused(list.id) },
                    )
                }
            }
        }
    }
}

/** The videos of [list], or what there is in their place, which take the focus with [ListsPlace.videos]. */
@Composable
private fun Videos(
    list: VideoList,
    lists: ListsLoader,
    place: ListsPlace,
    takesFocus: MutableState<Boolean>,
    empty: EmptyText,
    onOpen: (Video) -> Unit,
    sections: (VideoRow) -> List<VideoRow>,
) {
    val feed = remember(lists) { lists.feed(list) }
    FeedInTurn(
        feed, Modifier.focusRequester(place.videos).arrowsStay(), takesFocus, start = gridStart,
        empty = { hadFocus ->
            LaunchedEffect(place) { place.leaveVideos(hadFocus) }
            Message(MessageKind.Empty, empty.title, empty.body, action = null, onAction = {}, start = gridStart, icon = empty.icon)
        },
    ) { rows, takesFocusNow ->
        val state = rememberGridState()
        val row = rows.first()
        // Gone from here while a held key still ran ahead: no card is to take the focus back.
        LaunchedEffect(place.among) { if (!place.among) state.letGo() }
        LaunchedEffect(feed) { lists.seen(list) }
        VideoGrid(
            remember(row) { sections(row) }, state, onOpen, onNearEnd = { feed.loadMore(0) },
            Modifier.padding(start = gridStart), takesFocusNow,
        )
    }
}

/**
 * Keeps one more row in sight past the one with the focus, under [top] free px, and the rows where they stand at the start.
 * It is asked again on every frame of the way, and has to say the same place each time.
 */
private class OneBeyond(private val top: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val whole = floor((containerSize - top) / size)
        return offset - offset.coerceIn(top + size, top + (whole - 2) * size)
    }
}
