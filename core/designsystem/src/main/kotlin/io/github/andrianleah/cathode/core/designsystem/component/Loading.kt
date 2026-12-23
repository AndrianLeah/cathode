package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/** A page that is on its way: Material's shapes, one after the other. */
@Composable
fun Loading(modifier: Modifier = Modifier, start: Dp = Space.pageStart) {
    PageMiddle(modifier, start) { LoadingShape() }
}

/** Those shapes alone, where only a part of a page is on its way. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingShape() = LoadingIndicator(Modifier.size(Size.loadingContainer).testTag("loading"), SysColor.primary)
