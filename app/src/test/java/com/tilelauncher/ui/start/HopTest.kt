package com.tilelauncher.ui.start

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HopTest {

    @Test
    fun `le saut part de la place de la tuile et finit invisible en l'air`() {
        assertEquals(0f, hopOut(0f).liftFraction, 0f)
        assertEquals(1f, hopOut(0f).alpha, 0f)
        assertEquals(1f, hopOut(0f).scale, 0f)
        assertEquals(0f, hopOut(1f).alpha, 0f)
        assertTrue(hopOut(1f).liftFraction > 1f)
    }

    @Test
    fun `la tuile est encore visible au-dessus du doigt quand elle arrive en haut`() {
        val top = hopOut(0.6f)
        assertEquals(1f, top.alpha, 0.001f)
        assertTrue(top.liftFraction > 1f)
    }

    @Test
    fun `le retour repose la tuile exactement à sa place`() {
        assertEquals(0f, hopIn(0f).alpha, 0f)
        val end = hopIn(1f)
        assertEquals(0f, end.liftFraction, 0f)
        assertEquals(1f, end.scale, 0f)
        assertEquals(1f, end.alpha, 0f)
    }
}
