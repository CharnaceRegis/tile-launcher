package com.tilelauncher.ui.start

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PullDownTest {

    @Test
    fun eligibleDownwardSwipeCounts() {
        assertTrue(isPullDown(dx = 10f, dy = 100f, threshold = 80f, eligible = true))
    }

    @Test
    fun swipeThatShouldScrollDoesNot() {
        assertFalse(isPullDown(dx = 0f, dy = 300f, threshold = 80f, eligible = false))
    }

    @Test
    fun shortOrUpwardSwipeDoesNot() {
        assertFalse(isPullDown(dx = 0f, dy = 79f, threshold = 80f, eligible = true))
        assertFalse(isPullDown(dx = 0f, dy = -200f, threshold = 80f, eligible = true))
    }

    @Test
    fun upwardSwipeCountsOnlyWhereAllowed() {
        assertTrue(isListSwipe(dx = 0f, dy = -100f, threshold = 80f, down = false, up = true))
        assertFalse(isListSwipe(dx = 0f, dy = -100f, threshold = 80f, down = true, up = false))
        assertFalse(isListSwipe(dx = 0f, dy = 100f, threshold = 80f, down = false, up = true))
    }

    @Test
    fun diagonalSwipeIsLeftToThePager() {
        assertFalse(isPullDown(dx = -90f, dy = 120f, threshold = 80f, eligible = true))
    }
}
