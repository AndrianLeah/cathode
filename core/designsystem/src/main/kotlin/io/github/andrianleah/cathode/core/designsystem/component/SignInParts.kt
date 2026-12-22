package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** One thing to do on the phone: its number and, on the same line, the words. */
@Composable
fun Step(number: Int, text: String, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(Space.step4)) {
        ExactText(number.toString(), Type.headlineSmallEmphasized, SysColor.onSurfaceVariant, Modifier.width(Space.step12))
        ExactText(text, Type.titleMedium, SysColor.onSurface, Modifier.padding(top = Space.step4), maxLines = Int.MAX_VALUE)
    }
}

/** What Cathode waits for, and goes on by itself after. */
@Composable
fun WaitingLine(text: String, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(Space.step4), Alignment.CenterVertically) {
        LoadingShape()
        ExactText(text, Type.titleMedium, SysColor.onSurfaceVariant)
    }
}
