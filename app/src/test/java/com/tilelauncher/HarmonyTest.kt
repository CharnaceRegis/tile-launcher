package com.tilelauncher

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tilelauncher.ui.theme.Accents
import com.tilelauncher.ui.theme.suggestedPartner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HarmonyTest {
    private fun argb(hex: Long) = Color(hex).toArgb()

    @Test
    fun suggestsANeighbouringHue() {
        assertEquals(argb(0xFF6A00FF), suggestedPartner(argb(0xFF0050EF))) // cobalt → indigo
        assertEquals(argb(0xFF0050EF), suggestedPartner(argb(0xFF1BA1E2))) // cyan → cobalt
        assertEquals(argb(0xFF76608A), suggestedPartner(argb(0xFF647687))) // acier → mauve, terne pour terne
    }

    @Test
    fun everyAccentGetsAnotherOne() {
        Accents.all.forEach { (_, color) ->
            val partner = suggestedPartner(color.toArgb())
            assertNotNull(partner)
            assertNotEquals(color.toArgb(), partner)
        }
    }

    @Test
    fun nothingOutsideThePalette() {
        assertNull(suggestedPartner(argb(0xFF123456)))
    }
}
