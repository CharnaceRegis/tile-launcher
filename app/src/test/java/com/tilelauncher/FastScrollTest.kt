package com.tilelauncher

import com.tilelauncher.ui.applist.dragIndex
import com.tilelauncher.ui.applist.scrollFraction
import com.tilelauncher.ui.applist.scrollIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class FastScrollTest {
    @Test
    fun `the thumb covers the whole list and never leaves it`() {
        assertEquals(0, scrollIndex(scrollFraction(-50f, 800f), 120))
        assertEquals(60, scrollIndex(scrollFraction(400f, 800f), 120))
        assertEquals(119, scrollIndex(scrollFraction(900f, 800f), 120))
    }

    @Test
    fun `releasing the thumb leaves it where the drag put it`() {
        val hidden = 27
        for (first in 0..hidden) {
            assertEquals(first, dragIndex(scrollFraction(first.toFloat(), hidden.toFloat()), hidden))
        }
    }

    @Test
    fun `no travel or empty list stays at the top`() {
        assertEquals(0f, scrollFraction(10f, 0f), 0f)
        assertEquals(0, scrollIndex(1f, 0))
    }
}
