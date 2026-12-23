package io.github.andrianleah.cathode.feature.player

import androidx.annotation.StringRes
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.andrianleah.cathode.core.designsystem.component.ChannelButton
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.KeyPace
import io.github.andrianleah.cathode.core.designsystem.component.isDown
import io.github.andrianleah.cathode.core.designsystem.component.saysAll
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.About
import io.github.andrianleah.cathode.core.model.Figure
import io.github.andrianleah.cathode.core.model.PlayerState

/**
 * What the service, and whoever made the video, say of it. The focus is on its channel, which [onChannel] opens; from
 * there Down reads on, and the numbers and the channel go up with the text.
 */
@Composable
internal fun DescriptionPane(state: PlayerState, entry: FocusRequester, onChannel: () -> Unit) =
    Pane(stringResource(R.string.player_description), Modifier.testTag("description pane")) {
        val about = state.about
        val channel = about?.channel
        val reading = rememberReading(Type.bodyMedium)
        val keys = remember(reading) { DescriptionKeys(reading) }
        Box(Modifier.fillMaxSize().onKeyEvent { keys.on(it, toChannel = entry.takeIf { channel != null }) }) {
            // The text's own focus. It stands behind it, not around: around the channel it would take its Back.
            Spacer(
                Modifier
                    .matchParentSize()
                    .testTag("description text's focus")
                    .focusRequester(if (channel == null) entry else keys.text)
                    .onFocusChanged { keys.onText = it.isFocused }
                    .focusable()
                    .then(about?.description?.ifEmpty { null }?.let { Modifier.saysAll(it) } ?: Modifier),
            )
            if (about == null) return@Box
            Read(reading) {
                Column(Modifier.padding(bottom = Space.pageTop), Arrangement.spacedBy(Space.step8)) {
                    Figures(about, state.live)
                    if (channel != null) ChannelButton(channel, onChannel, Modifier.testTag("description's channel").focusRequester(entry))
                    if (about.description.isNotEmpty()) {
                        LongText(about.description, Type.bodyMedium, SysColor.onSurface, Size.pane, Modifier.testTag("description text"))
                    }
                }
            }
        }
    }

/** Up and Down through a description: between its channel and its text, and along the text. */
@Stable
private class DescriptionKeys(private val reading: Reading) {
    val text = FocusRequester()
    var onText = false
    private val pace = KeyPace()

    /** [toChannel] gives the focus to the channel, when there is one. */
    fun on(event: KeyEvent, toChannel: FocusRequester?): Boolean {
        val down = event.isDown(Key.DirectionDown)
        if (!down && !event.isDown(Key.DirectionUp)) return false
        when {
            pace.tooSoon(event) -> Unit
            reading.step(down) -> if (!onText) text.requestFocus()
            !down && onText -> toChannel?.requestFocus()
        }
        return true
    }
}

/** The numbers of a video, each over what it counts; a sentence they could not be found in stands as it is. */
@Composable
private fun Figures(about: About, live: Boolean) {
    val figures = listOfNotNull(
        about.likes?.let { Counted(Figure(it, it), R.string.player_likes) },
        about.views?.let { Counted(it, if (live) R.string.player_watching else R.string.player_views) },
        about.published?.let { Counted(it, if (live) R.string.player_started else R.string.player_published) },
    )
    if (figures.isEmpty()) return
    FlowRow(
        Modifier.testTag("figures"), Arrangement.spacedBy(Space.step14), Arrangement.spacedBy(Space.step4),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        for ((figure, label) in figures) {
            val value = figure.value
            if (value == null) {
                ExactText(figure.text, Type.bodyMedium, SysColor.onSurfaceVariant, maxLines = 2)
            } else {
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    ExactText(value, Type.headlineSmallEmphasized, SysColor.onSurface)
                    ExactText(stringResource(label), Type.bodySmall, SysColor.onSurfaceVariant)
                }
            }
        }
    }
}

private data class Counted(val figure: Figure, @StringRes val label: Int)
