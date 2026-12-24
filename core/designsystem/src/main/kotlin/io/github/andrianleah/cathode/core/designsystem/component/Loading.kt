package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** A page that is on its way: Material's shapes, one after the other. */
@Composable
fun Loading(modifier: Modifier = Modifier, start: Dp = Space.pageStart) {
    PageMiddle(modifier, start) { LoadingShape() }
}

/** Those shapes alone, where only a part of a page is on its way; [small] where that is a line of text. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingShape(small: Boolean = false) = LoadingIndicator(
    // Required: in the place of a line that is less tall it stands past it, as much above as below.
    Modifier.requiredSize(if (small) Size.loadingContainerSmall else Size.loadingContainer).testTag("loading"), SysColor.primary,
)

/** What a line of text is on its way for, where that line will be. */
@Composable
fun LoadingLine(text: String, modifier: Modifier = Modifier) {
    Row(modifier.height(Type.bodyMedium.line), Arrangement.spacedBy(Space.step4), Alignment.CenterVertically) {
        LoadingShape(small = true)
        ExactText(text, Type.bodyMedium, SysColor.onSurfaceVariant)
    }
}
