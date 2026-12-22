package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import io.github.andrianleah.cathode.core.designsystem.token.CathodeColor
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor

/** The most lines of a caption: what is said in more of them would cover the picture. */
private const val CAPTION_LINES = 3

/** What is said, in a dark box as wide as its longest line; nothing when nobody speaks. */
@Composable
fun CaptionBox(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    Box(
        modifier
            .widthIn(max = Size.caption)
            .background(CathodeColor.badgeScrim, RoundedCornerShape(Corner.small))
            .padding(horizontal = Space.step6, vertical = Space.step2),
    ) {
        ExactText(text, style.copy(textAlign = TextAlign.Center), SysColor.onSurface, maxLines = CAPTION_LINES, hugsLines = true)
    }
}
