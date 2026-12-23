package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/**
 * Words to search for, as tall as a key so that they line up with the keyboard. The first [typed] letters are those you
 * have typed already, and what comes after them stands out. [past]: you have searched for it before.
 */
@Composable
fun SuggestionRow(text: String, typed: Int, past: Boolean, onChoose: () -> Unit, modifier: Modifier = Modifier) {
    val remote = rememberRemote()
    val quiet = remote.content(SysColor.onSurfaceVariant)
    Row(
        modifier
            .button(remote, onClick = onChoose)
            .saysAll(text)
            .height(Size.key)
            .container(remote, rest = null, corner = Size.key / 2, pressed = Corner.small)
            .padding(horizontal = Space.step8),
        Arrangement.spacedBy(Space.step6),
        Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (past) R.drawable.symbol_history else R.drawable.symbol_search),
            contentDescription = null,
            Modifier.size(Size.iconButtonSmall),
            quiet,
        )
        ExactText(
            // One text, not two: some scripts join their letters across where what you typed ends.
            remember(text, typed, quiet) {
                buildAnnotatedString {
                    withStyle(Type.titleSmallIncreased.toSpanStyle().copy(color = quiet)) { append(text.take(typed)) }
                    append(text.drop(typed))
                }
            },
            Type.titleSmallIncreasedEmphasized,
            remote.content(SysColor.onSurface),
        )
    }
}
