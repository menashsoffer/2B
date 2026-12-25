package com.menash.myself.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.LiquidColors
import com.menash.myself.core.designsystem.theme.Motion

/** One bar of a chart: a tube that fills to [share] (0..1). [index] delays it, so a row fills like a wave. */
@Composable
fun LiquidTube(share: Float, index: Int, modifier: Modifier = Modifier, height: Dp = 96.dp, stepMillis: Int = 45) {
    var poured by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { poured = true }
    val duration = Motion.duration(Motion.medium)
    val level by animateFloatAsState(
        targetValue = if (poured) share else 0f,
        animationSpec = tween(duration * 3, delayMillis = if (duration == 0) 0 else index * stepMillis, easing = Motion.easing),
        label = "liquid_tube",
    )
    Box(
        modifier = modifier.fillMaxWidth().height(height).clip(AppShapes.pill).background(LiquidColors.emptyBar),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(level.coerceIn(0f, 1f))
                .clip(AppShapes.pill)
                .background(Brush.verticalGradient(listOf(LiquidColors.top, LiquidColors.middle, LiquidColors.bottom))),
        )
    }
}
