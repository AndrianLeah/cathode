package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.andrianleah.cathode.core.designsystem.token.Space

/** What stands alone on a page, in the middle of the room beside the rail. */
@Composable
internal fun PageMiddle(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.fillMaxSize().padding(start = Space.pageStart, end = Space.playerSide),
        contentAlignment = Alignment.Center,
    ) { content() }
}
