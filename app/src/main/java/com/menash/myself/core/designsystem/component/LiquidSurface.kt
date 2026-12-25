package com.menash.myself.core.designsystem.component

import kotlin.math.exp
import kotlin.math.sin

/**
 * The top of a liquid as a row of springs, in dp. Positive offsets are below the resting line.
 * Pure Kotlin, so the motion can be tested without a screen.
 */
class LiquidSurface(val columns: Int = 44) {
    class Drop(var x: Float, var y: Float, var vx: Float, var vy: Float, val radius: Float)

    private val offsets = FloatArray(columns)
    private val speeds = FloatArray(columns)
    private val falling = mutableListOf<Drop>()

    /** Splashed drops still in the air; [Drop.x] is 0..1 across, [Drop.y] is dp from the resting line. */
    val drops: List<Drop> get() = falling

    var time: Float = 0f
        private set

    val calm: Boolean get() = falling.isEmpty() && offsets.all { it in -0.05f..0.05f } && speeds.all { it in -1f..1f }

    fun step(seconds: Float) {
        val total = seconds.coerceIn(0f, MAX_STEP)
        time += total
        val dt = total / 2
        repeat(2) {
            for (i in 0 until columns) {
                val left = offsets[(i - 1).coerceAtLeast(0)]
                val right = offsets[(i + 1).coerceAtMost(columns - 1)]
                speeds[i] += ((left + right - 2 * offsets[i]) * 900f - offsets[i] * 26f - speeds[i] * 2.1f) * dt
            }
            for (i in 0 until columns) offsets[i] = (offsets[i] + speeds[i] * dt).coerceIn(-LIMIT, LIMIT)
        }
        val each = falling.iterator()
        while (each.hasNext()) {
            val drop = each.next()
            drop.vy += 900f * total
            drop.x += drop.vx * total
            drop.y += drop.vy * total
            if (drop.vy > 0 && drop.y >= 0f) {
                push(drop.x, 60f)
                each.remove()
            }
        }
    }

    /** Presses the surface down around [at] (0..1); a negative [force] lifts it. */
    fun push(at: Float, force: Float) {
        val centre = at.coerceIn(0f, 1f) * (columns - 1)
        for (i in 0 until columns) {
            val distance = (i - centre) / 3f
            speeds[i] += force * exp(-distance * distance)
        }
    }

    /** Something fell in: a deep hollow and a crown of drops. */
    fun splash(at: Float) {
        push(at, 1_300f)
        for (i in 0 until 9) {
            val side = (i - 4) / 4f
            falling += Drop(at.coerceIn(0f, 1f), -2f, side * 0.35f, -(230f + 50f * (i % 3) - 60f * side * side), 2.5f + i % 3)
        }
    }

    /** Offset from the resting line at [at] (0..1) for a vessel [width] dp wide, waves included. */
    fun offset(at: Float, width: Float): Float {
        val position = at.coerceIn(0f, 1f) * (columns - 1)
        val index = position.toInt().coerceAtMost(columns - 2)
        val spring = offsets[index] + (offsets[index + 1] - offsets[index]) * (position - index)
        val x = at * width
        return spring + sin(x * 0.022f + time * 1.9f) * 5f + sin(x * 0.051f - time * 2.7f) * 2.4f
    }

    private companion object {
        const val MAX_STEP = 1f / 30
        const val LIMIT = 120f
    }
}
