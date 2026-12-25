package com.menash.myself.core.designsystem

import com.menash.myself.core.designsystem.component.LiquidSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LiquidSurfaceTest {
    private fun LiquidSurface.run(seconds: Float) = repeat((seconds * 60).toInt()) { step(1f / 60) }

    @Test
    fun untouched_staysCalm_andOnlyTheAmbientWavesMove() {
        val surface = LiquidSurface()
        surface.run(2f)
        assertTrue(surface.calm)
        repeat(21) { assertTrue(abs(surface.offset(it / 20f, 328f)) <= 7.4f) }
        assertEquals(2f, surface.time, 0.01f)
    }

    @Test
    fun aTouch_pressesDownUnderTheFinger_thenSettles() {
        val surface = LiquidSurface()
        val before = surface.offset(0.5f, 328f)
        surface.push(0.5f, 420f)
        surface.step(1f / 60)
        assertTrue(surface.offset(0.5f, 328f) > before + 1f)
        assertFalse(surface.calm)
        surface.run(20f)
        assertTrue(surface.calm)
    }

    @Test
    fun aSplash_throwsDropsUp_andTheyFallBackIn() {
        val surface = LiquidSurface()
        surface.splash(0.5f)
        assertEquals(9, surface.drops.size)
        surface.run(0.1f)
        assertTrue(surface.drops.all { it.y < 0f })
        surface.run(2f)
        assertTrue(surface.drops.isEmpty())
    }

    @Test
    fun aLongPauseOrWildForce_neverBlowsUp() {
        val surface = LiquidSurface()
        repeat(200) { surface.push(it / 200f, 5_000f) }
        surface.step(30f)
        surface.run(5f)
        repeat(21) { assertTrue(abs(surface.offset(it / 20f, 328f)) <= 130f) }
        surface.run(30f)
        assertTrue(surface.calm)
    }
}
