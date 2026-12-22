package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.PillButton
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.designsystem.R as Look

/** From the screen's bottom to over the button. */
internal val OVER_SKIP = Space.step16 + Size.buttonMedium

/** Goes past [part], the one the video is in. */
@Composable
internal fun BoxScope.SkipButton(part: Segment, onSkip: () -> Unit, place: FocusRequester) = PillButton(
    Look.drawable.symbol_fast_forward_filled, stringResource(part.kind.skipLabel), onSkip,
    Modifier
        .align(Alignment.BottomEnd)
        .padding(end = Space.playerSide, bottom = Space.step16)
        .testTag("skip")
        .focusRequester(place),
)

private val SegmentKind.skipLabel: Int
    get() = when (this) {
        SegmentKind.Sponsor -> R.string.player_skip_sponsor
        SegmentKind.SelfPromotion -> R.string.player_skip_self_promotion
        SegmentKind.Reminder -> R.string.player_skip_reminder
        SegmentKind.Intro -> R.string.player_skip_intro
        SegmentKind.Outro -> R.string.player_skip_outro
        SegmentKind.Recap -> R.string.player_skip_recap
        SegmentKind.NotMusic -> R.string.player_skip_not_music
    }
