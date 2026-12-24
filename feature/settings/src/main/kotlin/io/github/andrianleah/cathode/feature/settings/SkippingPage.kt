package io.github.andrianleah.cathode.feature.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.ListRow
import io.github.andrianleah.cathode.core.designsystem.component.Trailing
import io.github.andrianleah.cathode.core.model.SegmentKind
import io.github.andrianleah.cathode.core.model.Settings

/** The kinds of part, as they stand; and of each its name and what it is. */
private val KINDS = listOf(
    SegmentKind.Sponsor, SegmentKind.SelfPromotion, SegmentKind.Reminder, SegmentKind.Intro, SegmentKind.Outro,
    SegmentKind.Recap, SegmentKind.NotMusic,
)

@get:StringRes
private val SegmentKind.kindName: Int
    get() = when (this) {
        SegmentKind.Sponsor -> R.string.settings_skip_sponsor
        SegmentKind.SelfPromotion -> R.string.settings_skip_self_promotion
        SegmentKind.Reminder -> R.string.settings_skip_reminder
        SegmentKind.Intro -> R.string.settings_skip_intro
        SegmentKind.Outro -> R.string.settings_skip_outro
        SegmentKind.Recap -> R.string.settings_skip_recap
        SegmentKind.NotMusic -> R.string.settings_skip_not_music
    }

@get:StringRes
private val SegmentKind.body: Int
    get() = when (this) {
        SegmentKind.Sponsor -> R.string.settings_skip_sponsor_body
        SegmentKind.SelfPromotion -> R.string.settings_skip_self_promotion_body
        SegmentKind.Reminder -> R.string.settings_skip_reminder_body
        SegmentKind.Intro -> R.string.settings_skip_intro_body
        SegmentKind.Outro -> R.string.settings_skip_outro_body
        SegmentKind.Recap -> R.string.settings_skip_recap_body
        SegmentKind.NotMusic -> R.string.settings_skip_not_music_body
    }

/** Which parts of a video are skipped by themselves: a switch for each kind. */
@Composable
internal fun SkippingPage(settings: Settings) {
    val skipped by settings.skipped.collectAsStateWithLifecycle()
    var on by rememberSaveable { mutableStateOf(KINDS.first()) }
    Rows(
        stringResource(R.string.settings_row_skip), KINDS, on, { on = it }, remember { FocusRequester() },
        row = { kind, modifier ->
            ListRow(
                stringResource(kind.kindName), Trailing.Switch(kind in skipped),
                onPress = { settings.setSkipped(kind, kind !in skipped) }, modifier,
            )
        },
        beside = { kind -> Lines(stringResource(kind.body), stringResource(R.string.settings_skip_button)) },
    )
}
