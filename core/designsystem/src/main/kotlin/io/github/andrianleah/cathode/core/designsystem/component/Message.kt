package io.github.andrianleah.cathode.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.graphics.shapes.RoundedPolygon
import io.github.andrianleah.cathode.core.designsystem.R
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** What a [Message] is about, which decides its shape, icon and colours. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
enum class MessageKind(
    @param:DrawableRes internal val icon: Int,
    internal val shape: RoundedPolygon,
    internal val container: Color,
    internal val content: Color,
) {
    Offline(
        R.drawable.symbol_wifi_off,
        MaterialShapes.Cookie9Sided,
        SysColor.surfaceContainerHigh,
        SysColor.onSurfaceVariant,
    ),
    Error(R.drawable.symbol_error, MaterialShapes.Sunny, SysColor.errorContainer, SysColor.error),
    Upcoming(
        R.drawable.symbol_live_tv,
        MaterialShapes.Cookie6Sided,
        SysColor.surfaceContainerHigh,
        SysColor.onSurfaceVariant,
    ),
    SignedOut(
        R.drawable.symbol_subscriptions,
        MaterialShapes.Cookie7Sided,
        SysColor.surfaceContainerHigh,
        SysColor.onSurfaceVariant,
    ),
    Empty(
        R.drawable.symbol_schedule,
        MaterialShapes.Cookie6Sided,
        SysColor.surfaceContainerHigh,
        SysColor.onSurfaceVariant,
    ),
}

/**
 * A page with nothing to show says why, and what to do about it, if anything. Its button takes the focus, unless
 * [takesFocus] is false. It stands in the middle of the room beside the rail, or of what begins [start] from the
 * screen's side.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Message(
    kind: MessageKind,
    title: String,
    body: String,
    action: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    takesFocus: Boolean = true,
    start: Dp = Space.pageStart,
    @DrawableRes icon: Int = kind.icon,
) {
    val button = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (takesFocus && action != null) button.requestFocus() }
    val sign = @Composable {
        Box(
            Modifier.size(Size.messageShape).background(kind.container, kind.shape.toShape()).testTag("message shape"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(Size.iconMessage), kind.content)
        }
    }
    Said(title, body, modifier, start, sign) {
        if (action != null) {
            Spacer(Modifier.height(Space.step12))
            ActionButton(action, onAction, Modifier.focusRequester(button))
        }
    }
}

/** What a page says when that is all it has: a [sign], a [title] and a [body] under it, whose line stays free without one. */
@Composable
internal fun Said(
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    start: Dp = Space.pageStart,
    sign: @Composable () -> Unit,
    under: @Composable ColumnScope.() -> Unit = {},
) = PageMiddle(modifier, start) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        sign()
        Spacer(Modifier.height(Space.step12))
        Words(title, Type.displaySmallEmphasized, SysColor.onSurface, Modifier.testTag("message title"))
        Spacer(Modifier.height(Space.step4))
        if (body != null) Words(body, Type.bodyMedium, SysColor.onSurfaceVariant, Modifier.testTag("message body"))
        else Spacer(Modifier.height(Type.bodyMedium.lineHeight.value.dp))
        under()
    }
}

@Composable
private fun Words(text: String, style: TextStyle, color: Color, modifier: Modifier) =
    ExactText(text, style.copy(textAlign = TextAlign.Center), color, modifier.widthIn(max = Size.message), Int.MAX_VALUE)
