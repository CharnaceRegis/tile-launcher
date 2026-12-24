package com.tilelauncher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.tilelauncher.data.LauncherSettings
import java.time.LocalDateTime
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

// Teintes voisines plutôt que complémentaires : deux opposées donnent un milieu grisâtre dans un dégradé.
private const val HUE_STEP = 40f
// Poids des écarts de saturation et de luminosité, en degrés de teinte : un terne appelle un terne.
private const val SATURATION_WEIGHT = 100f
private const val VALUE_WEIGHT = 30f

private class Hsv(val hue: Float, val saturation: Float, val value: Float)

private fun Color.hsv(): Hsv {
    val max = maxOf(red, green, blue)
    val delta = max - minOf(red, green, blue)
    val sector = when {
        delta == 0f -> 0f
        max == red -> (green - blue) / delta
        max == green -> (blue - red) / delta + 2
        else -> (red - green) / delta + 4
    }
    return Hsv((sector * 60 + 360) % 360, if (max == 0f) 0f else delta / max, max)
}

/** La couleur d'accent qui s'accorde le mieux avec [argb] dans un dégradé ; null hors de la palette. */
fun suggestedPartner(argb: Int): Int? {
    val colors = Accents.all.map { it.second }
    val base = colors.firstOrNull { it.toArgb() == argb }?.hsv() ?: return null
    return colors.filter { it.toArgb() != argb }.minBy {
        val other = it.hsv()
        val gap = abs(base.hue - other.hue)
        abs(min(gap, 360 - gap) - HUE_STEP) +
            SATURATION_WEIGHT * abs(base.saturation - other.saturation) +
            VALUE_WEIGHT * abs(base.value - other.value)
    }.toArgb()
}

/**
 * Les réglages tels qu'affichés à [now] : en mode aléatoire, la journée est découpée en tranches égales depuis minuit.
 * Le tirage se déduit du numéro de tranche et de [LauncherSettings.gradientSeed] : ni alarme ni tâche de fond.
 */
fun LauncherSettings.withDailyColors(now: LocalDateTime): LauncherSettings {
    val perDay = gradientRandomPerDay
    if (!gradient || perDay <= 0) return this
    val slot = now.toLocalDate().toEpochDay() * perDay + now.toLocalTime().toSecondOfDay() * perDay / 86_400
    // Un paquet mélangé par série de tranches : pas deux fois la même couleur avant d'avoir épuisé la palette.
    val colors = Accents.all.map { it.second.toArgb() }
    // La graine avance d'un cran dans le paquet : un nouveau tirage demandé change donc de couleur.
    val draw = slot + gradientSeed
    val from = colors.shuffled(Random(draw.floorDiv(colors.size)))[draw.mod(colors.size)]
    return copy(gradientFrom = from, gradientTo = suggestedPartner(from) ?: gradientTo)
}
