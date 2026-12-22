package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Badge

/** A video's length, or LIVE, on the corner of its picture. */
@Composable
fun BadgePill(badge: Badge, modifier: Modifier = Modifier) {
    val live = badge is Badge.Live
    Box(
        modifier = modifier
            .height(Size.badge)
            .background(if (live) SysColor.primary else CathodeColor.badgeScrim, CircleShape)
            .padding(horizontal = Space.step4),
        contentAlignment = Alignment.Center,
    ) {
        ExactText(badge.label(), Type.labelMedium, if (live) SysColor.onPrimary else CathodeColor.onVideo)
    }
}

/** The badge in words. */
@Composable
internal fun Badge.label(): String = when (this) {
    Badge.Live -> stringResource(R.string.card_badge_live)
    is Badge.Text -> text
}
