package io.github.andrianleah.cathode.feature.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.Choice
import io.github.andrianleah.cathode.core.designsystem.component.Question
import io.github.andrianleah.cathode.core.model.AppVersion
import io.github.andrianleah.cathode.core.model.UpdateState
import io.github.andrianleah.cathode.core.model.UpdateState.Downloading
import io.github.andrianleah.cathode.core.model.UpdateState.Failed
import io.github.andrianleah.cathode.core.model.UpdateState.Installing
import io.github.andrianleah.cathode.core.model.UpdateState.NotAllowed
import io.github.andrianleah.cathode.core.model.UpdateState.Offer
import io.github.andrianleah.cathode.core.model.UpdateState.Ready
import io.github.andrianleah.cathode.core.model.Updates
import io.github.andrianleah.cathode.core.navigation.LocalQuiet
import io.github.andrianleah.cathode.core.navigation.StandsOver
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private const val MEGABYTE = 1_000_000f

/**
 * Asks whether to install a newer version, over whichever page shows, and says how that goes until it is over. It comes in
 * a quiet moment, and from then on stays through all that follows. [version] is the one that runs.
 */
@Composable
internal fun UpdateQuestion(updates: Updates, version: AppVersion) {
    val state = updates.state.collectAsStateWithLifecycle()
    val now by remember(state) { derivedStateOf { state.value.inMegabytes() } }
    val offer = now as? Offer
    val quiet = LocalQuiet.current
    var asks by remember { mutableStateOf(false) }
    LaunchedEffect(offer != null) {
        if (offer != null) quiet.now.first { it }
        asks = offer != null
    }
    // What it says last is still seen as it goes, and Android's own question does not say how large the download was.
    var last by remember { mutableStateOf<Offer?>(null) }
    var download by remember { mutableStateOf<Downloading?>(null) }
    if (offer != null) last = offer
    if (offer is Downloading) download = offer
    StandsOver(asks && offer != null) {
        last?.let { asked ->
            Asked(asked, download, version, updates) { (state.value as? Downloading)?.part ?: if (asked is Downloading) asked.part else 1f }
        }
    }
}

/** One question for all of them, so that what stays the same stays where it is. [part] is read as it is drawn. */
@Composable
private fun Asked(offer: Offer, download: Downloading?, version: AppVersion, updates: Updates, part: () -> Float) {
    val later = Choice(stringResource(R.string.update_later), updates::later)
    Question(
        title = when (offer) {
            is Ready -> stringResource(R.string.update_ready, offer.version.name)
            is Downloading, is Installing -> stringResource(R.string.update_downloading, offer.version.name)
            is NotAllowed -> stringResource(R.string.update_allow)
            is Failed -> stringResource(R.string.update_failed)
        },
        body = when (offer) {
            is Ready -> offer.version.changes.joinToString("\n")
            is Downloading -> stringResource(R.string.update_progress, offer.bytes.toInt(), offer.total.toInt())
            is Installing -> download?.total?.toInt()?.let { stringResource(R.string.update_progress, it, it) }.orEmpty()
            is NotAllowed -> stringResource(R.string.update_allow_body)
            is Failed -> stringResource(R.string.update_failed_body, version.name)
        },
        first = when (offer) {
            is Ready -> Choice(stringResource(R.string.update_now), updates::update)
            is Downloading -> Choice(stringResource(R.string.update_cancel), updates::later)
            is Installing -> null // Android asks now, over this.
            is NotAllowed -> Choice(stringResource(R.string.update_settings), updates::openSettings)
            is Failed -> Choice(stringResource(R.string.update_again), updates::update)
        },
        second = when (offer) {
            is Ready, is Failed -> later
            is NotAllowed -> later.copy(label = stringResource(R.string.update_not_now))
            is Downloading, is Installing -> null
        },
        onDismiss = updates::later,
        progress = part.takeIf { offer is Downloading || offer is Installing },
    )
}

/** With the sizes of a download in whole MB, as they are read: it is asked again only when one of them is another. */
private fun UpdateState.inMegabytes(): UpdateState =
    if (this is Downloading) copy(bytes = bytes.inMegabytes(), total = total.inMegabytes()) else this

private fun Long.inMegabytes() = (this / MEGABYTE).roundToInt().toLong()

private val Downloading.part: Float get() = if (total > 0) bytes.toFloat() / total else 0f
