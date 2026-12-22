package io.github.andrianleah.cathode.feature.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.cathode.core.designsystem.component.CaptionBox
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.model.Player

/** What is said, in the middle and [bottom] from the end of what it stands on; it makes room for what comes there. */
@Composable
internal fun BoxScope.Caption(player: Player, style: TextStyle, bottom: Dp) {
    val said by player.caption.collectAsStateWithLifecycle()
    val up by animateDpAsState(bottom, Springs.defaultSpatial(), label = "caption")
    CaptionBox(said, style, Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = -up.toPx() }.testTag("caption"))
}
