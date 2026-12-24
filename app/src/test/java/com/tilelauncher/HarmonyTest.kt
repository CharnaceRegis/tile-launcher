package com.tilelauncher

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tilelauncher.ui.theme.Accents
import com.tilelauncher.ui.theme.suggestedPartner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import com.tilelauncher.data.LauncherSettings
import com.tilelauncher.ui.theme.withDailyColors
import java.time.LocalDateTime
import org.junit.Assert.assertTrue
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

    private val random = LauncherSettings(gradient = true, gradientRandomPerDay = 4)
    private fun colorsAt(hour: Int, day: Int = 1) = random.withDailyColors(LocalDateTime.of(2026, 1, day, hour, 0)).gradientFrom

    @Test
    fun randomColorsHoldForASlotThenChange() {
        assertEquals(colorsAt(6), colorsAt(11))
        // Une journée entière à 4 tranches, puis le lendemain : cinq couleurs, toutes différentes.
        val drawn = listOf(colorsAt(0), colorsAt(6), colorsAt(12), colorsAt(18), colorsAt(0, day = 2))
        assertTrue(drawn.zipWithNext().count { (a, b) -> a == b } <= 1)
        assertTrue(drawn.toSet().size >= 4)
    }

    @Test
    fun aNewSeedDrawsAnotherColorInTheSameSlot() {
        val now = LocalDateTime.of(2026, 1, 1, 9, 0)
        val drawn = (0..3).map { random.copy(gradientSeed = it).withDailyColors(now).gradientFrom }
        assertTrue(drawn.zipWithNext().count { (a, b) -> a == b } <= 1)
        assertTrue(drawn.toSet().size >= 3)
    }

    @Test
    fun randomColorsComeInMatchingPairs() {
        val shown = random.withDailyColors(LocalDateTime.of(2026, 1, 1, 9, 0))
        assertEquals(suggestedPartner(shown.gradientFrom), shown.gradientTo)
    }

    @Test
    fun chosenColorsStayWhenRandomIsOff() {
        val now = LocalDateTime.of(2026, 1, 1, 9, 0)
        val fixed = random.copy(gradientRandomPerDay = 0)
        assertEquals(fixed, fixed.withDailyColors(now))
        val plain = random.copy(gradient = false)
        assertEquals(plain, plain.withDailyColors(now))
    }
}

