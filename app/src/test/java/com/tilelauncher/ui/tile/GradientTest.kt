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
    fun waveCrossesTheMiddleAndComesBack() {
        assertEquals(0.5f, waveEdge(0f), 0.001f)
        assertTrue(waveEdge(0.25f) > 0.55f && waveEdge(0.75f) < 0.45f)
        assertEquals(0.5f, waveEdge(1f), 0.001f)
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
