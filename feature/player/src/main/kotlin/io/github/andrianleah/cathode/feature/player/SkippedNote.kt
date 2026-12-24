package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type
import io.github.andrianleah.cathode.core.model.Segment
import io.github.andrianleah.cathode.core.designsystem.R as Look

/** Says that [part] was skipped, where its button would stand. It takes no focus: OK brings the controls, as always. */
@Composable
internal fun BoxScope.SkippedNote(part: Segment) = Row(
    Modifier
        .align(Alignment.BottomEnd)
        .padding(end = Space.playerSide, bottom = Space.step16 + (Size.buttonMedium - Size.buttonSmall) / 2)
        .testTag("skipped")
        .height(Size.buttonSmall)
        .background(CathodeColor.badgeScrim, CircleShape)
        .padding(horizontal = Space.step8),
    horizontalArrangement = Arrangement.spacedBy(Space.step4),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(
        painterResource(Look.drawable.symbol_fast_forward), contentDescription = null,
        Modifier.size(Size.iconButtonMedium), SysColor.onSurface,
    )
    ExactText(stringResource(R.string.player_skipped, stringResource(part.kind.partName)), Type.titleMedium, SysColor.onSurface)
}
