package io.github.andrianleah.cathode.feature.search

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.R as Symbols
import io.github.andrianleah.cathode.core.designsystem.component.Listening
import io.github.andrianleah.cathode.core.designsystem.component.Message
import io.github.andrianleah.cathode.core.designsystem.component.MessageKind
import io.github.andrianleah.cathode.core.designsystem.component.OK
import io.github.andrianleah.cathode.core.designsystem.component.isRepeated
import io.github.andrianleah.cathode.core.feed.CouldNotRead
import kotlinx.coroutines.launch

/** How far the page has come. */
private sealed interface Phase {
    /** Android asks whether Cathode may use the microphone; after two times No it only says No. */
    data object Asks : Phase
    data object Listens : Phase
    data object NotAllowed : Phase
    data class Failed(val why: Deaf.Why) : Phase
}

/**
 * Listens for what to search for: [onHeard] has it, once. When the focus goes to the rail, or you leave Cathode, it lets
 * the microphone go and says [onLeave]. When it says why it heard nothing, one more [asked] than before listens again.
 */
@Composable
internal fun ListenPage(ear: Ear, asked: Int, onHeard: (String) -> Unit, onLeave: () -> Unit) {
    fun first() = if (ear.mayListen) Phase.Listens else Phase.Asks
    var phase by remember { mutableStateOf(first()) }
    LaunchedEffect(asked) { if (phase == Phase.NotAllowed || phase is Phase.Failed) phase = first() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        phase = if (allowed) Phase.Listens else Phase.NotAllowed
    }
    when (val now = phase) {
        Phase.Asks -> Waits { LaunchedEffect(Unit) { ask.launch(Manifest.permission.RECORD_AUDIO) } }
        Phase.Listens -> Hears(
            remember { Listener(ear) }, onHeard, onDeaf = { phase = Phase.Failed(it) },
            onLeave = { if (phase == Phase.Listens) onLeave() },
        )
        Phase.NotAllowed -> NotAllowed(onBack = { if (ear.mayListen) phase = Phase.Listens })
        is Phase.Failed -> NotHeard(now.why, onAgain = { phase = Phase.Listens })
    }
}

/** Has the focus, unseen, for whatever key comes: a page without it would never hear of Back or Left. */
@Composable
private fun Waits(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(modifier.fillMaxSize().focusRequester(focus).testTag("listens").focusable()) { content() }
}

@Composable
private fun Hears(listener: Listener, onHeard: (String) -> Unit, onDeaf: (Deaf.Why) -> Unit, onLeave: () -> Unit) {
    val words by listener.words.collectAsStateWithLifecycle()
    val level = listener.level.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(listener) {
        val listening = scope.launch {
            val said = try {
                listener.listen()
            } catch (deaf: Deaf) {
                return@launch onDeaf(deaf.why)
            }
            onHeard(said)
        }
        // Itself, as the page that goes with it may wait for a frame until you are back.
        onPauseOrDispose { listening.cancel() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { onLeave() }
    var hadFocus by remember { mutableStateOf(false) }
    Waits(
        Modifier
            .onFocusChanged {
                if (hadFocus && !it.isFocused) onLeave()
                hadFocus = it.isFocused
            }
            .onKeyEvent { event ->
                (event.key in OK).also { if (it && event.type == KeyEventType.KeyDown && !event.isRepeated) listener.enough() }
            }
            .semantics(mergeDescendants = true) {},
    ) {
        Listening(
            level::value,
            title = words.ifBlank { stringResource(R.string.search_listening) },
            hint = if (words.isBlank()) stringResource(R.string.search_listening_hint) else null,
        )
    }
}

/** [onBack]: you are here again, as from Android's settings, where the microphone may have been allowed meanwhile. */
@Composable
private fun NotAllowed(onBack: () -> Unit) {
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onBack() }
    Message(
        MessageKind.Empty,
        stringResource(R.string.search_not_allowed),
        stringResource(R.string.search_not_allowed_body),
        stringResource(R.string.search_not_allowed_settings),
        onAction = { openSettings(context) },
        icon = Symbols.drawable.symbol_mic,
    )
}

/** Cathode's own page there or, on a TV without one, the first. */
private fun openSettings(context: Context) = listOf(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    Intent(Settings.ACTION_SETTINGS),
).firstOrNull { settings ->
    try {
        context.startActivity(settings)
        true
    } catch (e: ActivityNotFoundException) {
        Log.w("CathodeSearch", "No page for ${settings.action}", e)
        false
    }
}.let { }

@Composable
private fun NotHeard(why: Deaf.Why, onAgain: () -> Unit) = when (why) {
    Deaf.Why.NotUnderstood -> Message(
        MessageKind.Empty,
        stringResource(R.string.search_not_understood),
        stringResource(R.string.search_not_understood_body),
        stringResource(R.string.search_not_understood_again),
        onAgain,
        icon = Symbols.drawable.symbol_mic,
    )
    Deaf.Why.Offline -> CouldNotRead(offline = true, onAgain)
    Deaf.Why.Broken -> CouldNotRead(offline = false, onAgain)
}
