package com.tilelauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSamplingTest {

    @Test
    fun smallImageIsNotSampled() {
        assertEquals(1, sampleSize(longest = 100, targetMax = 100))
        assertEquals(1, sampleSize(longest = 200, targetMax = 100))
        assertEquals(1, sampleSize(longest = 399, targetMax = 100))
    }

    @Test
    fun largeImageIsDividedByTwiceTheTarget() {
        assertEquals(2, sampleSize(longest = 400, targetMax = 100))
        assertEquals(40, sampleSize(longest = 8000, targetMax = 100))
    }

    @Test
    fun nullOrNegativeTargetDoesNotDivideByZero() {
        assertEquals(1, sampleSize(longest = 8000, targetMax = 0))
        assertEquals(1, sampleSize(longest = 8000, targetMax = -5))
    }
}
