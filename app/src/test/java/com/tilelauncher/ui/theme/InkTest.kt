package com.tilelauncher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InkTest {

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun whiteOnCobaltBlackOnLime() {
        assertEquals(Color.White, inkOn(Color(0xFF0050EF)))
        assertEquals(Color.Black, inkOn(Color(0xFFA4C400)))
    }

    @Test
    fun inkIsTheMostContrastedOnEveryAccent() {
        Accents.all.forEach { (_, color) ->
            val ink = inkOn(color)
            val other = if (ink == Color.White) Color.Black else Color.White
            assertTrue("$color", contrast(ink, color) >= contrast(other, color))
        }
    }
}
