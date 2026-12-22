package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Space

/** What stands alone on a page, in the middle of the room beside the rail, or of what begins [start] from the side. */
@Composable
internal fun PageMiddle(modifier: Modifier = Modifier, start: Dp = Space.pageStart, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.fillMaxSize().padding(start = start, end = Space.playerSide),
        contentAlignment = Alignment.Center,
    ) { content() }
}
