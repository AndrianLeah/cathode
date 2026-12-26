package io.github.andrianleah.cathode.feature.player

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import io.github.andrianleah.cathode.core.designsystem.component.OK
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.model.Connection
import io.github.andrianleah.cathode.core.model.Phase
import io.github.andrianleah.cathode.core.model.Player
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** What stands over the video. */
internal enum class Showing {
    Video, Controls, Seeking, UpNext, Settings, Captions, Comments, Chat, Description, Save, Channel;

    /** The video makes room for it. */
    val isBeside: Boolean get() = this >= Settings

    /** It is about one video, and goes with it. */
    val isAbout: Boolean get() = this >= Comments
}

/** How long the controls stay without a key, while the video plays. */
private const val ALONE_MS = 3_000L

private val ARROWS = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)
private val BACKWARD = setOf(Key.DirectionLeft, Key.MediaRewind)
private val FORWARD = setOf(Key.DirectionRight, Key.MediaFastForward)

/**
 * What shows over the video, and what each key of the remote does there. It hears every key before what is on the screen
 * does, so that none is lost while things come and go; those it has no use for go on to the button with the focus. [skips]
 * says which kinds of marked part are skipped by themselves.
 */
@Stable
internal class PlayerScreenState(
    private val player: Player,
    connection: Connection,
    private val scope: CoroutineScope,
    skips: () -> Set<SegmentKind>,
) {
    var showing by mutableStateOf(Showing.Video)
        private set

    /** What showed before the controls: the focus comes back to the button that opened it. */
    var before = Showing.Video
        private set

    /** Where Back from the channel's card leads: it can be opened from a description, too. */
    private var beforeChannel = Showing.Controls

    val notices = Notices(player, connection, reading = { reading }, onMessage = { show(Showing.Video) })
    val seek = SeekState(
        player, scope,
        onSent = { if (showing == Showing.Seeking && before != Showing.Controls) show(before) },
        onDropped = { if (showing == Showing.Seeking) show(Showing.Video) },
    )

    private val marked = MarkedParts(player, scope, skips, aiming = { seek.targetMs != null })
    private val bare get() = showing == Showing.Video && notices.message == null

    /** The marked part there is a button to skip, which has the focus: only over the video alone. */
    val offered: Segment? get() = marked.offered?.takeIf { bare }

    /** The marked part that was just skipped by itself, for a note in the same place: the next part's button goes first. */
    val skipped: Segment? get() = marked.skipped?.takeIf { bare && marked.offered == null }

    /** The keys that are down and did something here: what they do next, and that they come up, is no button's. */
    private val used = mutableSetOf<Key>()
    private var alone: Job? = null

    /** Whether something stands beside the video, or did when you began to seek: then it comes back. */
    private val reading get() = showing.isBeside || showing == Showing.Seeking && before.isBeside

    init {
        scope.launch {
            var last: String? = null
            player.state.collect { state ->
                when {
                    state.video?.id != last && showing.isAbout -> show(Showing.Video)
                    showing == Showing.Save && state.yours == null -> show(Showing.Controls)
                }
                last = state.video?.id
            }
        }
        scope.launch {
            player.state.map { it.phase }.distinctUntilChanged().collect { phase ->
                if (phase == Phase.Paused && showing == Showing.Video) show(Showing.Controls) else stayAWhile()
            }
        }
    }

    fun onKey(event: KeyEvent): Boolean {
        stayAWhile()
        val key = event.key
        return when (event.type) {
            KeyEventType.KeyUp -> used.remove(key)
            // Held, a key goes on seeking; anything else it does once, whatever has come to show meanwhile.
            KeyEventType.KeyDown if event.isRepeated && key in used -> {
                if (showing == Showing.Seeking) seek(key, event.nativeKeyEvent.run { eventTime - downTime })
                true
            }
            KeyEventType.KeyDown -> press(key).also { if (it) used += key }
            else -> false
        }
    }

    /** False when there is nothing left to go back from but the player. */
    fun onBack(): Boolean {
        when (showing) {
            Showing.Video -> return false
            Showing.Controls -> show(Showing.Video)
            Showing.Seeking -> { seek.cancel(); show(before) }
            Showing.Channel -> show(beforeChannel)
            else -> show(Showing.Controls)
        }
        return true
    }

    fun toggle() = if (player.state.value.phase == Phase.Paused) player.play() else player.pause()

    /** Goes past the part the video is in, or to the next video when nothing comes after it. */
    fun skip() {
        val end = offered?.endMs ?: return
        if (player.progress.value.endsAt(end)) player.next() else player.seekTo(end)
    }

    /** Plays one of the videos that follow; the engine still has their row to find it in, until it hears it is closed. */
    fun open(video: Video) {
        player.open(video)
        show(Showing.Video)
    }

    /** Opens one of those that stand beside the video. */
    fun open(pane: Showing) {
        if (pane == Showing.Channel) beforeChannel = if (showing == Showing.Description) showing else Showing.Controls
        show(pane)
    }

    /** Says whether [key] did something. */
    private fun press(key: Key): Boolean {
        when (key) {
            Key.MediaPlayPause -> if (player.state.value.phase == Phase.Paused) play() else pause()
            Key.MediaPlay -> play()
            Key.MediaPause, Key.MediaStop -> pause()
            Key.MediaPrevious -> player.previous()
            Key.MediaNext -> player.next()
            Key.MediaRewind, Key.MediaFastForward -> if (notices.message == null) seek(key)
            // Over the video there is only the message's button to go to.
            else -> return if (notices.message != null) key in ARROWS else pressHere(key)
        }
        return true
    }

    private fun pressHere(key: Key): Boolean {
        when (showing) {
            Showing.Video -> when (key) {
                in OK -> if (offered != null) return false else show(Showing.Controls)
                Key.DirectionUp, Key.DirectionDown -> show(Showing.Controls)
                else -> return seek(key)
            }
            Showing.Controls -> when (key) {
                Key.DirectionUp -> show(Showing.Seeking)
                Key.DirectionDown -> if (!player.state.value.upNext?.cards.isNullOrEmpty()) show(Showing.UpNext)
                else -> return false
            }
            Showing.Seeking -> when (key) {
                Key.DirectionDown -> { seek.confirm(); show(Showing.Controls) }
                in OK -> { seek.confirm(); show(before) }
                Key.DirectionUp -> Unit
                else -> return seek(key)
            }
            Showing.UpNext -> when (key) {
                Key.DirectionUp -> show(Showing.Controls)
                else -> return false
            }
            else -> return false
        }
        return true
    }

    /** One step, once the video's length is known; says whether [key] is one that seeks. */
    private fun seek(key: Key, heldMs: Long = 0): Boolean {
        if (key !in FORWARD && key !in BACKWARD) return false
        if (seek.step(forward = key in FORWARD, heldMs)) show(Showing.Seeking)
        return true
    }

    private fun play() {
        player.play()
        if (showing == Showing.Controls) show(Showing.Video)
    }

    private fun pause() {
        player.pause()
        if (showing == Showing.Video && notices.message == null) show(Showing.Controls)
    }

    private fun show(next: Showing) {
        val last = showing
        if (next == last) return
        val read = reading
        if (last == Showing.UpNext) player.browsing(false)
        if (next == Showing.UpNext) player.browsing(true)
        if (next == Showing.Controls || next == Showing.Seeking) before = last
        showing = next
        if (reading != read) player.reading(reading)
        stayAWhile()
    }

    /** What nobody uses goes by itself, but not while the video is paused or waits. */
    private fun stayAWhile() {
        alone?.cancel()
        if (showing != Showing.Controls && showing != Showing.Seeking) return
        if (player.state.value.phase != Phase.Playing) return
        alone = scope.launch {
            delay(ALONE_MS)
            show(Showing.Video)
        }
    }
}
