package com.menash.myself.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.Motion

/** Three rings that spread like a drop in water, once, when [key] changes. Nothing on the first drawing. */
@Composable
fun Modifier.waterRings(key: Any?, color: Color = AreaTone.Teal.color): Modifier {
    val duration = Motion.duration(RING_MILLIS)
    val share = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(key) }
    LaunchedEffect(key) {
        if (key != seen && duration > 0) {
            share.snapTo(0f)
            share.animateTo(1f, tween(duration, easing = Motion.easing))
        }
        seen = key
    }
    return drawWithContent {
        drawContent()
        if (share.value < 1f) repeat(RINGS) { ring ->
            val at = ((share.value - ring * 0.18f) / (1f - (RINGS - 1) * 0.18f)).coerceIn(0f, 1f)
            if (at > 0f) drawCircle(color.copy(alpha = (1f - at) * 0.5f), at * size.maxDimension * 0.7f, Offset(size.width / 2, size.height / 2), style = Stroke(2.dp.toPx()))
        }
    }
}

private const val RINGS = 3
private const val RING_MILLIS = 900
