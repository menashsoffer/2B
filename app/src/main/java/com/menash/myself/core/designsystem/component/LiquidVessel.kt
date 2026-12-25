package com.menash.myself.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.menash.myself.core.designsystem.theme.AppShapes
import com.menash.myself.core.designsystem.theme.AppType
import com.menash.myself.core.designsystem.theme.LiquidColors
import com.menash.myself.core.designsystem.theme.Motion
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * A figure inside a vessel of living liquid. [level] (0..1) is how full it is, and must mean something the
 * [detail] line says. Touch makes waves, and a new [splashKey] drops something in. With system animations
 * off it stands still. The gestures never consume, so the page under the finger still scrolls.
 */
@Composable
fun LiquidVessel(
    level: Float,
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
    splashKey: Any? = null,
    height: Dp = 248.dp,
    onClick: (() -> Unit)? = null,
) {
    val moving = Motion.duration(Motion.medium) != 0
    val target = level.coerceIn(0f, 1f)
    val shown = remember { Animatable(0f) }
    val surface = remember { LiquidSurface() }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(target, moving) {
        if (moving) shown.animateTo(target, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessVeryLow))
        else shown.snapTo(target)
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
        if (splashKey != seen && moving) surface.splash(0.5f)
        seen = splashKey
    }
    val measurer = rememberTextMeasurer()
    val body = remember { Path() }
    val back = remember { Path() }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(AppShapes.card)
            .background(LiquidColors.vessel)
            .border(1.dp, LiquidColors.vesselBorder, AppShapes.card)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = "$label $value. $detail" }
            .pointerInput(surface) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    surface.push(down.position.x / size.width, 420f)
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { change ->
                            val moved = change.positionChange()
                            val force = min(110f, (abs(moved.x) + abs(moved.y)) * 5f)
                            if (force > 0f) surface.push(change.position.x / size.width, force)
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        // Reading the frame here redraws the canvas without recomposing the screen.
        if (frame >= 0) {
            val head = TextLayouts(
                label = measurer.measure(label, AppType.body.centred(), constraints = widthOf(size.width)),
                value = measurer.measure(value, AppType.hero, maxLines = 1, softWrap = false),
                detail = measurer.measure(detail, AppType.body.centred(), constraints = widthOf(size.width)),
            )
            drawTexts(head, LiquidColors.textInAir)
            if (shown.value > 0f) {
                val line = size.height * (1f - shown.value.coerceIn(0f, FULL))
                waterline(back, surface, line - 9.dp.toPx(), mirrored = true)
                drawPath(back, LiquidColors.backWave)
                waterline(body, surface, line, mirrored = false)
                drawPath(
                    body,
                    Brush.verticalGradient(
                        0f to LiquidColors.top, 0.35f to LiquidColors.middle, 1f to LiquidColors.bottom,
                        startY = line, endY = size.height,
                    ),
                )
                clipPath(body) {
                    drawBubbles(surface.time, line)
                    drawTexts(head, LiquidColors.textInLiquid)
                }
                drawPath(body, LiquidColors.crest, style = Stroke(2.5.dp.toPx()))
                surface.drops.forEach { drop ->
                    drawCircle(LiquidColors.top, drop.radius.dp.toPx(), Offset(drop.x * size.width, line + drop.y.dp.toPx()))
                }
            }
        }
    }
}

/** A full vessel keeps a little air, so there is always a surface to see. */
private const val FULL = 0.94f

private class TextLayouts(val label: TextLayoutResult, val value: TextLayoutResult, val detail: TextLayoutResult)

private fun TextStyle.centred() = copy(textAlign = TextAlign.Center)

private fun DrawScope.widthOf(width: Float): Constraints =
    Constraints.fixedWidth((width - 32.dp.toPx()).toInt().coerceAtLeast(0))

private fun DrawScope.drawTexts(texts: TextLayouts, color: Color) {
    val gap = 4.dp.toPx()
    val room = size.width - 32.dp.toPx()
    val shrink = min(1f, room / texts.value.size.width.coerceAtLeast(1))
    val total = texts.label.size.height + texts.value.size.height + texts.detail.size.height + 2 * gap
    var y = (size.height - total) / 2
    drawText(texts.label, color, Offset(16.dp.toPx(), y))
    y += texts.label.size.height + gap
    scale(shrink, pivot = Offset(size.width / 2, y + texts.value.size.height / 2)) {
        drawText(texts.value, color, Offset((size.width - texts.value.size.width) / 2, y))
    }
    y += texts.value.size.height + gap
    drawText(texts.detail, color, Offset(16.dp.toPx(), y))
}

private fun DrawScope.waterline(path: Path, surface: LiquidSurface, line: Float, mirrored: Boolean) {
    path.reset()
    val edge = 4.dp.toPx()
    path.moveTo(-edge, size.height + edge)
    val steps = surface.columns - 1
    for (i in 0..steps) {
        val at = i / steps.toFloat()
        val y = line + surface.offset(if (mirrored) 1f - at else at, size.width.toDp().value).dp.toPx()
        path.lineTo(if (i == 0) -edge else if (i == steps) size.width + edge else at * size.width, y)
    }
    path.lineTo(size.width + edge, size.height + edge)
    path.close()
}

private fun DrawScope.drawBubbles(time: Float, line: Float) {
    val depth = size.height - line
    for (i in 0 until 9) {
        val climb = (time * (0.07f + 0.02f * (i % 4)) + i * 0.37f) % 1f
        val x = size.width * ((i * 0.618f + 0.1f) % 1f) + sin(time * 1.4f + i) * 6.dp.toPx()
        drawCircle(
            LiquidColors.bubble.copy(alpha = LiquidColors.bubble.alpha * (1f - climb)),
            (2f + i % 3 * 1.4f).dp.toPx(),
            Offset(x, size.height - climb * depth),
            style = Stroke(1.2.dp.toPx()),
        )
    }
}
