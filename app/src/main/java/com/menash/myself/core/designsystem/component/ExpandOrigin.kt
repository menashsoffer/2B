package com.menash.myself.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned

/** Where the last tapped card sits, so the screen it opens grows out of it (Motion.growFrom). Not state: only read when a screen opens. */
class ExpandOrigin {
    private var center: Offset? = null

    val transform: TransformOrigin get() = center?.let { TransformOrigin(it.x, it.y) } ?: TransformOrigin.Center

    internal fun from(card: LayoutCoordinates) {
        if (!card.isAttached) return
        val root = card.findRootCoordinates().size
        if (root.width == 0 || root.height == 0) return
        val at = card.boundsInRoot().center
        center = Offset((at.x / root.width).coerceIn(0f, 1f), (at.y / root.height).coerceIn(0f, 1f))
    }
}

val LocalExpandOrigin = staticCompositionLocalOf { ExpandOrigin() }

/** Keeps where this card is, and returns a click that remembers it before [onClick]. */
@Composable
internal fun expandingClick(holder: CardPlace, onClick: () -> Unit): () -> Unit {
    val origin = LocalExpandOrigin.current
    return {
        holder.coordinates?.let(origin::from)
        onClick()
    }
}

internal class CardPlace { var coordinates: LayoutCoordinates? = null }

internal fun Modifier.placedIn(holder: CardPlace): Modifier = onGloballyPositioned { holder.coordinates = it }
