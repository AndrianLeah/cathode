package io.github.andrianleah.cathode.core.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import io.github.andrianleah.cathode.core.model.VideoList

/** The place among [all] lists, kept while the page is away and when the app has to stop; at first, the videos of the first. */
@Composable
internal fun rememberListsPlace(all: List<VideoList>): ListsPlace = rememberSaveable(
    saver = listSaver(
        save = { listOf(it.on, it.shown, it.among) },
        restore = { (on, shown, among) ->
            if (all.count { it.id == on || it.id == shown } == setOf(on, shown).size) ListsPlace(on as String, shown as String, among as Boolean) else null
        },
    ),
) { ListsPlace(all.first().id, all.first().id, among = true) }

/** Where you are on a page of lists: on one of them, or [among] its videos. Lists are known by their ids. */
@Stable
internal class ListsPlace(on: String, shown: String, among: Boolean) {
    /** The list you are on, or whose videos you are among. */
    var on by mutableStateOf(on)
        private set

    /** The list whose videos show: the one you are on, once you rest there. */
    var shown by mutableStateOf(shown)
        private set

    /** The focus is among the videos, or is to go there as they come. */
    var among by mutableStateOf(among)
        private set

    /** The focus is to go to the list you are on, as soon as its row is there to take it. */
    var owed by mutableStateOf(false)
        private set

    /** Another one when the videos that show come again. */
    var turn by mutableIntStateOf(0)
        private set

    /** What the videos that show, or what shows in their place, take the focus with. */
    val videos = FocusRequester()
    private val rows = mutableMapOf<String, FocusRequester>()

    fun row(id: String): FocusRequester = rows.getOrPut(id) { FocusRequester() }

    /** Gives the focus back to where it was; false when nothing is there to take it yet. */
    fun requestFocus(): Boolean = if (among) videos.requestFocus() else toList()

    /** Goes to the row of the list you are on. */
    fun toList(): Boolean {
        among = false
        owed = true
        return row(on).requestFocus()
    }

    /** Goes to the videos of the list you are on; those that do not show yet, or come [again], take the focus as they come. */
    fun toVideos(again: Boolean) {
        owed = false
        among = true
        if (again) turn++
        if (shown != on) rest() else if (!again) videos.requestFocus()
    }

    /** There are no videos to be among. */
    fun leaveVideos(takesFocus: Boolean) {
        if (takesFocus) toList() else among = false
    }

    fun rest() {
        shown = on
    }

    fun onFocused(id: String) {
        on = id
        among = false
        owed = false
    }
}
