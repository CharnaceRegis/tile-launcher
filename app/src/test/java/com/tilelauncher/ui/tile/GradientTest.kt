package com.tilelauncher.ui.tile

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GradientTest {

    @Test
    fun verticalSpanFollowsTheScreenHeight() {
        val (start, end) = gradientSpan(Offset(300f, 500f), 2000f, vertical = true)
        assertEquals(Offset(-300f, -500f), start)
        assertEquals(Offset(-300f, 1500f), end)
    }

    @Test
    fun horizontalSpanFollowsTheScreenWidth() {
        val (start, end) = gradientSpan(Offset(300f, 500f), 1080f, vertical = false)
        assertEquals(Offset(-300f, -500f), start)
        assertEquals(Offset(780f, -500f), end)
    }

    @Test
    fun cloudLayoutIsStablePerSeed() {
        assertEquals(cloudLayout(7), cloudLayout(7))
        assertNotEquals(cloudLayout(7), cloudLayout(8))
    }

    @Test
    fun waveShapeIsStablePerSeed() {
        assertEquals(waveShape(7), waveShape(7))
        assertNotEquals(waveShape(7), waveShape(8))
    }

    @Test
    fun waveOscillatesAroundTheMiddle() {
        repeat(50) { seed ->
            val edges = (0..100).map { waveEdge(waveShape(seed), it / 100f) }
            assertTrue(edges.all { it in 0.34f..0.66f })
            assertTrue(edges.max() - edges.min() > 0.06f)
        }
    }

    @Test
    fun cloudsUseBothColorsAndStayOnScreen() {
        repeat(50) { seed ->
            val clouds = cloudLayout(seed)
            assertEquals(setOf(true, false), clouds.map { it.isEnd }.toSet())
            assertTrue(clouds.all { it.x in 0f..1f && it.y in 0f..1f })
        }
    }
}
