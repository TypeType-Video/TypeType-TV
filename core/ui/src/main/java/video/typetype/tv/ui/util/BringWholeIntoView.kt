package video.typetype.tv.ui.util

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.toSize

// On a TV a list scrolls the focused button to a line about a third down the screen. For a tall item at the top of the
// list, this shows the whole item instead, so the list does not leave the top for a button low in it.
fun Modifier.bringWholeIntoView(): Modifier = this then BringWholeIntoViewElement

private data object BringWholeIntoViewElement : ModifierNodeElement<BringWholeIntoViewNode>() {
    override fun create() = BringWholeIntoViewNode()

    override fun update(node: BringWholeIntoViewNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "bringWholeIntoView"
    }
}

private class BringWholeIntoViewNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        bringIntoView { if (isAttached) requireLayoutCoordinates().size.toSize().toRect() else null }
    }
}
