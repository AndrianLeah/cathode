package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.util.lerp
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

private val REST = Type.titleLarge
private val ACTIVE = Type.headlineLargeEmphasized

/** The small title's size against the large one's. */
private val SMALLER = REST.fontSize.value / ACTIVE.fontSize.value

/**
 * A row's title, large while the row is the one you are on. It takes the large one's height always, and grows from its
 * bottom corner by scaling two texts that cross-fade, so nothing is measured again while it moves.
 */
@Composable
fun RowTitle(text: String, active: Boolean, modifier: Modifier = Modifier) {
    val grown by animateFloatAsState(if (active) 1f else 0f, Springs.defaultSpatial(), label = "row title")
    Box(
        modifier = modifier
            .height(with(LocalDensity.current) { ACTIVE.lineHeight.toDp() })
            .clearAndSetSemantics {
                this.text = AnnotatedString(text)
                heading()
            },
        contentAlignment = Alignment.BottomStart,
    ) {
        Look(text, REST, SysColor.onSurfaceVariant, alpha = { 1f - grown }, scale = { lerp(1f, 1f / SMALLER, grown) })
        Look(text, ACTIVE, SysColor.onSurface, alpha = { grown }, scale = { lerp(SMALLER, 1f, grown) })
    }
}

@Composable
private fun Look(text: String, style: TextStyle, color: Color, alpha: () -> Float, scale: () -> Float) {
    ExactText(
        text = text,
        style = style,
        color = color,
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha().coerceIn(0f, 1f) // The spring runs a little past its ends.
            scaleX = scale()
            scaleY = scale()
            transformOrigin = TransformOrigin(0f, 1f)
        },
    )
}
