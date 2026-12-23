package io.github.andrianleah.cathode.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/** What a [Key] shows of what it does. */
@Immutable
sealed interface KeyFace {
    /** A letter, or a few, as "123". */
    data class Sign(val text: String) : KeyFace
    data class Symbol(@param:DrawableRes val icon: Int) : KeyFace

    /** The space bar's line. */
    data object Space : KeyFace

    /** The microphone, on a red cookie a little larger than a key. */
    data object Voice : KeyFace
}

/** A key of Cathode's keyboard: square, unless [modifier] says how wide it is. [says] is what it is called. */
@Composable
fun Key(face: KeyFace, says: String, onPress: () -> Unit, modifier: Modifier = Modifier) {
    val remote = rememberRemote()
    Box(
        modifier
            .button(remote, onClick = onPress)
            .saysAll(says)
            .then(if (face == KeyFace.Space) Modifier.height(Size.key) else Modifier.size(Size.key))
            .then(
                if (face == KeyFace.Voice) Modifier.cookie(remote.fill(SysColor.primary))
                else Modifier.container(remote, rest = null, corner = Size.key / 2, pressed = Corner.small),
            ),
        Alignment.Center,
    ) {
        when (face) {
            is KeyFace.Sign -> ExactText(
                face.text,
                if (remote.focused) Type.titleMediumIncreasedEmphasized else Type.titleMediumIncreased,
                remote.content(SysColor.onSurface),
            )
            is KeyFace.Symbol -> Symbol(face.icon, remote.content(SysColor.onSurface))
            KeyFace.Space -> Line(remote.content(SysColor.onSurfaceVariant))
            KeyFace.Voice -> Symbol(R.drawable.symbol_mic_filled, remote.content(SysColor.onPrimary))
        }
    }
}

@Composable
private fun Symbol(@DrawableRes icon: Int, color: Color) =
    Icon(painterResource(icon), contentDescription = null, Modifier.size(Size.iconButtonMedium), color)

@Composable
private fun Line(color: Color) = Box(
    Modifier.fillMaxWidth().padding(horizontal = Space.step14).height(Space.step2).drawBehind {
        drawRoundRect(color, cornerRadius = CornerRadius(size.height / 2))
    },
)

/** Draws the cookie behind the microphone, which reaches past the key. */
@Composable
private fun Modifier.cookie(fill: State<Color>): Modifier {
    val path = remember { Path() }
    return drawBehind {
        COOKIE.outline(path)
        path.stand(size, (Size.key + Space.step3).toPx() / 2)
        drawPath(path, fill.value)
    }
}
