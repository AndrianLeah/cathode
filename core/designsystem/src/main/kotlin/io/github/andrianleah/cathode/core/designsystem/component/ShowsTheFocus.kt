package io.github.andrianleah.cathode.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode

/**
 * What stands in here shows by itself what has the focus, as every page and the rail do. With each step Compose would ask
 * the window for it too: that is Android's window manager, which the app waits for, for many frames when the TV is busy.
 * Only a magnifier follows the focus by that, so with one on it is asked.
 */
@Composable
fun Modifier.showsTheFocus(): Modifier = if (rememberMagnifier().value) this else this then AsksNoFurther

private data object AsksNoFurther : ModifierNodeElement<AsksNoFurtherNode>() {
    override fun create() = AsksNoFurtherNode()

    override fun update(node: AsksNoFurtherNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "showsTheFocus"
    }
}

private class AsksNoFurtherNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = Unit
}
