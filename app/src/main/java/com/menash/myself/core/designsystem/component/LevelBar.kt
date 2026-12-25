package com.menash.myself.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.menash.myself.core.designsystem.theme.AreaTone
import com.menash.myself.core.designsystem.theme.LiquidColors
import com.menash.myself.core.designsystem.theme.Motion
import com.menash.myself.core.designsystem.theme.appColors
import kotlin.math.sin

/**
 * How far along something is, as a tube of liquid lying on its side. It pours in when the screen opens, keeps
 * moving gently, and splashes when [splashKey] changes. Nothing is ever written on it.
 * [mark] is a line at a point of the bar, for example where today should have been.
 * Decorative: the sentence beside it says the same thing.
 */
@Composable
fun LevelBar(
    level: Float,
    modifier: Modifier = Modifier,
    color: Color = AreaTone.Teal.color,
    height: Dp = 16.dp,
    mark: Float? = null,
    splashKey: Any? = null,
) {
    val moving = Motion.duration(Motion.medium) != 0
    val target = level.coerceIn(0f, 1f)
    val shown = remember { Animatable(0f) }
    val surface = remember { LiquidSurface() }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(target, moving) {
        if (moving) shown.animateTo(target, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessVeryLow)) else shown.snapTo(target)
    }
    if (moving) LaunchedEffect(surface) {
        var last = 0L
        while (true) withInfiniteAnimationFrameNanos { now ->
            if (last != 0L) surface.step((now - last) / 1_000_000_000f)
            last = now
            frame = now
        }
    }
    var seen by remember { mutableStateOf(splashKey) }
    LaunchedEffect(splashKey) {
        if (splashKey != seen && moving) surface.splash(target)
        seen = splashKey
    }
    val track = MaterialTheme.appColors.cardBorder
    val ink = MaterialTheme.appColors.textPrimary
    val body = remember { Path() }
    Canvas(modifier.fillMaxWidth().height(height)) {
        // Reading the frame here redraws only this canvas. The bar grows from the reading side.
        if (frame >= 0) scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = round)
            drawLiquid(body, surface, shown.value.coerceIn(0f, 1f) * size.width, color, round)
            mark?.let {
                val over = 4.dp.toPx()
                drawRect(ink, Offset(it.coerceIn(0f, 1f) * size.width - 1.dp.toPx(), -over), Size(2.dp.toPx(), size.height + 2 * over))
            }
        }
    }
}

private fun DrawScope.drawLiquid(path: Path, surface: LiquidSurface, width: Float, color: Color, round: CornerRadius) {
    if (width <= 0f) return
    path.reset()
    path.addRoundRect(RoundRect(0f, 0f, width.coerceAtLeast(size.height), size.height, round))
    drawPath(path, color)
    clipPath(path) {
        val wave = Path().apply {
            moveTo(0f, 0f)
            var x = 0f
            while (x <= width + STEP) {
                lineTo(x, size.height * (0.36f + 0.16f * sin(x * 0.02f + surface.time * 1.9f) + 0.05f * sin(x * 0.047f - surface.time * 2.7f)))
                x += STEP
            }
            lineTo(width + STEP, 0f)
            close()
        }
        drawPath(wave, LiquidColors.shine)
    }
    surface.drops.forEach { drop ->
        drawCircle(color, (drop.radius * 0.7f).dp.toPx(), Offset(drop.x * size.width, (drop.y * 0.35f).dp.toPx()))
    }
}

private const val STEP = 8f

/** The parts of one whole, side by side. [parts] are sizes with their colours; an empty or zero part is left out. */
@Composable
fun SplitBar(parts: List<Pair<Long, Color>>, modifier: Modifier = Modifier, height: Dp = 16.dp) {
    val shown = parts.filter { it.first > 0 }
    if (shown.isEmpty()) return
    val poured = remember { Animatable(0f) }
    val moving = Motion.duration(Motion.medium) != 0
    LaunchedEffect(moving) {
        if (moving) poured.animateTo(1f, spring(stiffness = Spring.StiffnessLow)) else poured.snapTo(1f)
    }
    val whole = shown.sumOf { it.first.toDouble() }
    Canvas(modifier.fillMaxWidth().height(height)) {
        scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
            val gap = 2.dp.toPx()
            val room = size.width - gap * (shown.size - 1)
            var at = 0f
            shown.forEach { (value, color) ->
                val width = (value / whole * room).toFloat()
                drawRoundRect(color, Offset(at * poured.value, 0f), Size((width * poured.value).coerceAtLeast(2.dp.toPx()), size.height), CornerRadius(4.dp.toPx()))
                at += width + gap
            }
        }
    }
}
