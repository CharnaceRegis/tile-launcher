package com.tilelauncher.ui.tile

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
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
}
