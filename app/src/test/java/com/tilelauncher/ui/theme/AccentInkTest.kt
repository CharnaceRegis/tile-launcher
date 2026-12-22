package com.tilelauncher.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.tilelauncher.data.GradientStyle
import com.tilelauncher.ui.tile.Backdrop
import com.tilelauncher.ui.tile.inkShadow
import com.tilelauncher.ui.tile.squareInk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentInkTest {

    private val yellow = Color(0xFFE3C800)
    private val lime = Color(0xFFA4C400)
    private val cobalt = Color(0xFF0050EF)

    private fun gradient(from: Color, to: Color) =
        Backdrop.Gradient(from, to, GradientStyle.VERTICAL, Size(100f, 200f), emptyList())

    @Test
    fun onlyTheLightestAccentsTurnBlack() {
        val black = Accents.all.map { it.second }.filter { accentInk(it) == Color.Black }
        assertEquals(listOf(lime, Color(0xFFF0A30A), yellow), black)
    }

    @Test
    fun gradientLightAtBothEndsTurnsBlackWithoutShadow() {
        assertEquals(Color.Black, squareInk(cobalt, gradient(yellow, lime)))
        assertNull(inkShadow(gradient(yellow, lime)))
    }

    @Test
    fun gradientWithOneDarkEndStaysWhiteWithShadow() {
        listOf(gradient(yellow, cobalt), gradient(cobalt, yellow)).forEach {
            assertEquals(Color.White, squareInk(yellow, it))
            assertEquals(ImageTextShadow, inkShadow(it))
        }
    }

    @Test
    fun withoutBackdropTheAccentDecidesAndNoShadow() {
        assertEquals(Color.Black, squareInk(yellow, null))
        assertNull(inkShadow(null))
    }
}
