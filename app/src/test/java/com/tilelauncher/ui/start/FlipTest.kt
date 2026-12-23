package com.tilelauncher.ui.start

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlipTest {

    @Test
    fun flipStartsAndEndsFlat() {
        assertEquals(0f, flip(0f).rotationY, 0f)
        assertEquals(0f, flip(1f).rotationY, 0f)
        assertEquals(1f, flip(0.5f).alpha, 0f)
    }

    @Test
    fun iconIsNeverShownMirrored() {
        val angles = (0..100).map { flip(it / 100f).rotationY }
        assertTrue(angles.all { it in -90f..90f })
        assertTrue(angles.any { it > 45f })
        assertTrue(angles.any { it < -45f })
    }
}
