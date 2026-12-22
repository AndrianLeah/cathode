package io.github.andrianleah.cathode.core.designsystem.component

import androidx.collection.FloatFloatPair
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import io.github.andrianleah.cathode.core.designsystem.R
import io.github.andrianleah.cathode.core.designsystem.token.Corner
import io.github.andrianleah.cathode.core.designsystem.token.Size
import io.github.andrianleah.cathode.core.designsystem.token.Space
import io.github.andrianleah.cathode.core.designsystem.token.Springs
import io.github.andrianleah.cathode.core.designsystem.token.SysColor
import io.github.andrianleah.cathode.core.designsystem.token.Type

/**
 * An account to choose. With the focus its picture grows into a cookie that turns by one lobe, and its [address] shows;
 * the one [inUse] is a square at rest, its name on deep red. While it is [busy], since OK, it goes on turning.
 */
@Composable
fun AccountCard(
    name: String,
    address: String?,
    pictureUrl: String?,
    inUse: Boolean,
    busy: Boolean,
    onChoose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val remote = rememberRemote()
    Labelled(remote, name, address, inUse, modifier.choice(remote, inUse, onChoose)) {
        val grown = animateFloatAsState(if (remote.focused) 1f else 0f, Springs.defaultSpatial(), label = "account")
        Portrait(
            name, pictureUrl, Type.displaySmall,
            Modifier.intoCookie(if (inUse) FROM_SQUARE else FROM_CIRCLE, grown::value, turning(busy)),
            picture = Modifier.graphicsLayer {
                scaleX = lerp(Size.avatarPage / Size.avatarFocused, 1f, grown.value)
                scaleY = scaleX
            },
        )
    }
}

/** The way to add one more account, after the others. */
@Composable
fun AddAccountCard(label: String, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val remote = rememberRemote()
    Labelled(remote, label, under = null, chosen = false, modifier.button(remote, onClick = onAdd)) {
        val grown = animateFloatAsState(if (remote.focused) 1f else 0f, Springs.defaultSpatial(), label = "add account")
        Box(Modifier.intoCookie(FROM_CIRCLE, grown::value).background(SysColor.surfaceContainerHigh), Alignment.Center) {
            Icon(
                painterResource(R.drawable.symbol_person_add), contentDescription = null, Modifier.size(Size.iconMessage),
                if (remote.focused) SysColor.onSurface else SysColor.onSurfaceVariant,
            )
        }
    }
}

private val HEIGHT = Size.avatarFocused + Space.step6 + Size.buttonSmall + Space.step2 + Type.bodySmall.line

/** A picture over a [label] in a pill; with the focus, what else there is to know stands [under] it. */
@Composable
private fun Labelled(
    remote: Remote, label: String, under: String?, chosen: Boolean, modifier: Modifier, picture: @Composable () -> Unit,
) {
    val spoken = listOfNotNull(label, under).joinToString()
    Box(modifier.semantics { contentDescription = spoken }.size(Size.account, HEIGHT)) {
        Column(Modifier.fillMaxSize().clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
            picture()
            Spacer(Modifier.height(Space.step6))
            Box(
                Modifier
                    .widthIn(max = Size.account)
                    .height(Size.buttonSmall)
                    .container(
                        remote,
                        rest = if (chosen) SysColor.primaryContainer else null,
                        corner = if (chosen) Corner.large else Size.buttonSmall / 2,
                        pressed = Corner.small,
                    )
                    .padding(horizontal = Space.step8),
                Alignment.Center,
            ) {
                ExactText(
                    label,
                    if (chosen || remote.focused) Type.titleMediumEmphasized else Type.titleMedium,
                    remote.content(if (chosen) SysColor.onPrimaryContainer else SysColor.onSurface),
                )
            }
            if (under != null && remote.focused) {
                Spacer(Modifier.height(Space.step2))
                ExactText(under, Type.bodySmall, SysColor.onSurfaceVariant, Modifier.testTag("address"))
            }
        }
    }
}

private val CIRCLE = RoundedPolygon.circle(numVertices = 9).transformed { x, y -> FloatFloatPair(y, -x) }
private val SQUARE = RoundedPolygon.rectangle(
    width = 2f, height = 2f, rounding = CornerRounding(Corner.extraLarge / (Size.avatarPage / 2)),
)
private val FROM_CIRCLE = Morph(CIRCLE, COOKIE)
private val FROM_SQUARE = Morph(SQUARE, COOKIE)

/** From one lobe of nine to the next. */
private const val LOBE = 40f

/** Cuts a picture to [morph], which has [grown] into the larger cookie, from 0 to 1, and turned by a lobe on the way. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun Modifier.intoCookie(morph: Morph, grown: () -> Float, turned: () -> Float = { 0f }) =
    size(Size.avatarFocused).cutTo(
        reach = { lerp(Size.avatarPage, Size.avatarFocused, grown()).toPx() / 2 },
        degrees = { grown() * LOBE + turned() },
        outline = { morph.toPath(grown(), it) },
    )

/** How long Material's loading indicator takes for a whole turn, in ms. */
private const val TURN = 4666

/** How far something has turned, in degrees, that turns without end while it is [busy]. */
@Composable
private fun turning(busy: Boolean): () -> Float {
    if (!busy) return { 0f }
    val degrees = rememberInfiniteTransition(label = "account").animateFloat(
        0f, 360f, infiniteRepeatable(tween(TURN, easing = LinearEasing)), label = "account's turn",
    )
    return degrees::value
}
