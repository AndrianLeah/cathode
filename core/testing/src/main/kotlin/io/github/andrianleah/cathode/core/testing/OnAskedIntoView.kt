package io.github.andrianleah.cathode.core.testing

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView

/** Calls [then] when something within asks to be brought into view, and passes it on. */
internal data class OnAskedIntoView(val then: () -> Unit) : ModifierNodeElement<OnAskedIntoViewNode>() {
    override fun create() = OnAskedIntoViewNode(then)

    override fun update(node: OnAskedIntoViewNode) {
        node.then = then
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "onAskedIntoView"
    }
}

internal class OnAskedIntoViewNode(var then: () -> Unit) : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        then()
        bringIntoView { boundsProvider()?.translate(requireLayoutCoordinates().localPositionOf(childCoordinates, Offset.Zero)) }
    }
}
