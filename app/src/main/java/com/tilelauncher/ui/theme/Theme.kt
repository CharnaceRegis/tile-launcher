package com.tilelauncher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.tilelauncher.R
import com.tilelauncher.data.ThemeMode

/** The 20 Windows Phone 8 / 8.1 accent colors, with their name as a string resource. */
object Accents {
    val all: List<Pair<Int, Color>> = listOf(
        R.string.accent_lime to Color(0xFFA4C400),
        R.string.accent_green to Color(0xFF60A917),
        R.string.accent_emerald to Color(0xFF008A00),
        R.string.accent_teal to Color(0xFF00ABA9),
        R.string.accent_cyan to Color(0xFF1BA1E2),
        R.string.accent_cobalt to Color(0xFF0050EF),
        R.string.accent_indigo to Color(0xFF6A00FF),
        R.string.accent_violet to Color(0xFFAA00FF),
        R.string.accent_pink to Color(0xFFF472D0),
        R.string.accent_magenta to Color(0xFFD80073),
        R.string.accent_crimson to Color(0xFFA20025),
        R.string.accent_red to Color(0xFFE51400),
        R.string.accent_orange to Color(0xFFFA6800),
        R.string.accent_amber to Color(0xFFF0A30A),
        R.string.accent_yellow to Color(0xFFE3C800),
        R.string.accent_brown to Color(0xFF825A2C),
        R.string.accent_olive to Color(0xFF6D8764),
        R.string.accent_steel to Color(0xFF647687),
        R.string.accent_mauve to Color(0xFF76608A),
        R.string.accent_taupe to Color(0xFF87794E),
    )
    val Cobalt = Color(0xFF0050EF)
}

val Selawik = FontFamily(
    Font(R.font.selawik_light, FontWeight.Light),
    Font(R.font.selawik_semilight, FontWeight(350)),
    Font(R.font.selawik_regular, FontWeight.Normal),
    Font(R.font.selawik_semibold, FontWeight.SemiBold),
)

val SemiLight = FontWeight(350)

/** Text and glyphs on tiles are white in both themes. */
val OnTile = Color.White

/** Blanc ou noir, le plus contrasté (WCAG) sur [color] : l'encre d'une tuile dont la couleur est choisie. */
fun inkOn(color: Color): Color {
    val l = color.luminance()
    return if (1.05f / (l + 0.05f) >= (l + 0.05f) / 0.05f) Color.White else Color.Black
}

/**
 * Encre d'une surface à l'accent. Le blanc de Windows Phone reste, sauf sur les accents si clairs
 * qu'il s'y perd (jaune, lime, ambre).
 */
fun accentInk(accent: Color): Color =
    if (1.05f / (accent.luminance() + 0.05f) < MIN_WHITE_CONTRAST) Color.Black else OnTile

private const val MIN_WHITE_CONTRAST = 2.5f

/** Détache un texte blanc des zones claires d'une photo ou d'un dégradé. */
val ImageTextShadow = Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 1f), blurRadius = 6f)

@Immutable
data class MetroColors(
    val accent: Color,
    val background: Color,
    val foreground: Color,
    /** Secondary text. */
    val subtle: Color,
    /** Inactive surfaces, e.g. jump-grid letters with no apps, menus. */
    val chrome: Color,
    val isLight: Boolean,
)

fun metroColors(accent: Color, light: Boolean) = if (light) {
    MetroColors(accent, Color.White, Color.Black, Color(0xFF666666), Color(0xFFE5E5E5), isLight = true)
} else {
    MetroColors(accent, Color.Black, Color.White, Color(0xFF999999), Color(0xFF1F1F1F), isLight = false)
}

val LocalMetro = staticCompositionLocalOf { metroColors(Accents.Cobalt, light = false) }

@Composable
fun resolveLight(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.DARK -> false
    ThemeMode.LIGHT -> true
    ThemeMode.SYSTEM -> !isSystemInDarkTheme()
}

@Composable
fun MetroTheme(colors: MetroColors, content: @Composable () -> Unit) {
    val base = Typography()
    val typography = Typography(
        bodyLarge = base.bodyLarge.copy(fontFamily = Selawik),
        bodyMedium = base.bodyMedium.copy(fontFamily = Selawik),
        labelLarge = base.labelLarge.copy(fontFamily = Selawik),
        titleMedium = base.titleMedium.copy(fontFamily = Selawik),
        headlineSmall = base.headlineSmall.copy(fontFamily = Selawik, fontWeight = FontWeight.Light),
    )
    val scheme = if (colors.isLight) {
        lightColorScheme(
            primary = colors.accent,
            background = colors.background,
            surface = colors.background,
            surfaceContainer = colors.chrome,
            surfaceContainerHigh = colors.background,
            onSurface = colors.foreground,
        )
    } else {
        darkColorScheme(
            primary = colors.accent,
            background = colors.background,
            surface = colors.chrome,
            surfaceContainer = colors.chrome,
            surfaceContainerHigh = colors.chrome,
            onSurface = colors.foreground,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = typography) {
        CompositionLocalProvider(
            LocalMetro provides colors,
            LocalTextStyle provides TextStyle(fontFamily = Selawik, color = colors.foreground),
            content = content,
        )
    }
}
