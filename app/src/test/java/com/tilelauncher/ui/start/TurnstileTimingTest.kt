package com.tilelauncher.ui.start

import com.tilelauncher.ui.start.TurnstileTiming.IN_MS
import com.tilelauncher.ui.start.TurnstileTiming.OUT_MS
import com.tilelauncher.ui.start.TurnstileTiming.progress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TurnstileTimingTest {

    private val rows = 0..12

    @Test
    fun originLeavesLast() {
        // À chaque instant, l'élément touché est au plus aussi avancé que n'importe quel autre.
        var t = 0f
        while (t <= OUT_MS) {
            val origin = progress(t, screenRow = 0, rightHalf = false, isOrigin = true)
            for (row in rows) for (right in listOf(false, true)) {
                assertTrue("t=$t row=$row", origin <= progress(t, row, right, isOrigin = false))
            }
            t += 5f
        }
        // Et il ne bouge pas tant qu'un autre élément n'a pas fini.
        val lastOtherDone = rows.maxOf { row -> (1..OUT_MS.toInt()).first { progress(it.toFloat(), row, true, false) >= 1f } }
        assertTrue(progress(lastOtherDone - 1f, 0, false, isOrigin = true) < 1f)
    }

    @Test
    fun everythingIsGoneAtTheEndOfOut() {
        for (row in rows) for (right in listOf(false, true)) {
            assertEquals(1f, progress(OUT_MS, row, right, isOrigin = false), 0f)
        }
        assertEquals(1f, progress(OUT_MS, 0, false, isOrigin = true), 0f)
    }

    @Test
    fun everythingIsBackAtTheEndOfIn() {
        // Au retour il n'y a pas d'origine : tout est revenu à IN_MS.
        for (row in rows) for (right in listOf(false, true)) {
            assertEquals(1f, progress(IN_MS, row, right, isOrigin = false), 0f)
        }
    }

    @Test
    fun rowsAreStaggeredFromTheTop() {
        val t = 100f
        assertTrue(progress(t, 0, false, false) > progress(t, 3, false, false))
        assertTrue(progress(t, 3, false, false) > progress(t, 3, true, false))
        assertEquals(0f, progress(0f, 0, false, false), 0f)
    }
}
