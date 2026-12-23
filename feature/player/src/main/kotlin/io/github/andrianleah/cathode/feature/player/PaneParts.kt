package io.github.andrianleah.cathode.feature.player

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.cathode.core.designsystem.component.ExactText
import io.github.andrianleah.cathode.core.designsystem.component.LoadingShape
import io.github.andrianleah.cathode.core.designsystem.component.TextButton
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** What stands beside the video, [gap] under its [title]. */
@Composable
internal fun Pane(title: String, modifier: Modifier, gap: Dp = Space.step8, content: @Composable () -> Unit) = Column(modifier) {
    ExactText(title, Type.headlineLargeEmphasized, SysColor.onSurface, Modifier.semantics { heading() })
    Spacer(Modifier.height(gap))
    content()
}

/** What a pane says in place of what it has to show, and the one thing that may help. [entry] gives the focus to either. */
@Composable
internal fun Says(words: String, action: String? = null, onAction: () -> Unit = {}, entry: FocusRequester) =
    Column(Modifier.testTag("says").then(if (action == null) Modifier.focusRequester(entry).focusable() else Modifier)) {
        ExactText(words, Type.bodyMedium, SysColor.onSurfaceVariant, maxLines = Int.MAX_VALUE)
        if (action == null) return@Column
        Spacer(Modifier.height(Space.step8))
        TextButton(action, onAction, Modifier.testTag("says action").focusRequester(entry))
    }

/** What a pane has to show is on its way. The focus waits here for it. */
@Composable
internal fun PaneLoading(entry: FocusRequester) =
    Box(Modifier.fillMaxSize().padding(bottom = Size.paneFade).focusRequester(entry).focusable(), Alignment.Center) { LoadingShape() }
