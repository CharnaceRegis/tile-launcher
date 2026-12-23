package com.tilelauncher.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

enum class ThemeMode { DARK, LIGHT, SYSTEM }

enum class IconStyle { GLYPH, COLOR }

enum class GradientStyle { VERTICAL, HORIZONTAL, CLOUDS, WAVE, WAVE_HORIZONTAL }

data class LauncherSettings(
    val accent: Int = 0xFF0050EF.toInt(),
    val theme: ThemeMode = ThemeMode.DARK,
    /** Bumped whenever the background image file changes; 0 means no background. */
    val backgroundVersion: Long = 0,
    val parallax: Boolean = true,
    /** Dégradé à deux couleurs vu à travers les tuiles ; l'emporte sur la photo, qui reste en réserve. */
    val gradient: Boolean = false,
    val gradientFrom: Int = 0xFF1BA1E2.toInt(),
    val gradientTo: Int = 0xFFAA00FF.toInt(),
    val gradientStyle: GradientStyle = GradientStyle.VERTICAL,
    /** Disposition des taches en mode nuées. */
    val gradientSeed: Int = 0,
    /** Tirages de couleurs au hasard par jour ; 0 : les deux couleurs choisies restent. */
    val gradientRandomPerDay: Int = 0,
    val iconStyle: IconStyle = IconStyle.GLYPH,
    val iconPack: String? = null,
    val onboarded: Boolean = false,
)

class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<LauncherSettings> = _settings

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        write(next)
        _settings.value = next
    }

    private fun read() = LauncherSettings(
        accent = prefs.getInt("accent", LauncherSettings().accent),
        theme = enumOr(prefs.getString("theme", null), ThemeMode.DARK),
        backgroundVersion = prefs.getLong("backgroundVersion", 0),
        parallax = prefs.getBoolean("parallax", true),
        gradient = prefs.getBoolean("gradient", false),
        gradientFrom = prefs.getInt("gradientFrom", LauncherSettings().gradientFrom),
        gradientTo = prefs.getInt("gradientTo", LauncherSettings().gradientTo),
        gradientStyle = enumOr(prefs.getString("gradientStyle", null), GradientStyle.VERTICAL),
        gradientSeed = prefs.getInt("gradientSeed", 0),
        gradientRandomPerDay = prefs.getInt("gradientRandomPerDay", 0),
        iconStyle = enumOr(prefs.getString("iconStyle", null), IconStyle.GLYPH),
        iconPack = prefs.getString("iconPack", null),
        onboarded = prefs.getBoolean("onboarded", false),
    )

    private fun write(s: LauncherSettings) {
        prefs.edit()
            .putInt("accent", s.accent)
            .putString("theme", s.theme.name)
            .putLong("backgroundVersion", s.backgroundVersion)
            .putBoolean("parallax", s.parallax)
            .putBoolean("gradient", s.gradient)
            .putInt("gradientFrom", s.gradientFrom)
            .putInt("gradientTo", s.gradientTo)
            .putString("gradientStyle", s.gradientStyle.name)
            .putInt("gradientSeed", s.gradientSeed)
            .putInt("gradientRandomPerDay", s.gradientRandomPerDay)
            .putString("iconStyle", s.iconStyle.name)
            .putString("iconPack", s.iconPack)
            .putBoolean("onboarded", s.onboarded)
            .apply()
    }

    companion object {
        /** Settings that travel in a layout backup (device-specific ones like the background stay behind). */
        fun toJson(s: LauncherSettings): JSONObject = JSONObject()
            .put("accent", s.accent)
            .put("theme", s.theme.name)
            .put("parallax", s.parallax)
            .put("gradient", s.gradient)
            .put("gradientFrom", s.gradientFrom)
            .put("gradientTo", s.gradientTo)
            .put("gradientStyle", s.gradientStyle.name)
            .put("gradientSeed", s.gradientSeed)
            .put("gradientRandomPerDay", s.gradientRandomPerDay)
            .put("iconStyle", s.iconStyle.name)

        fun fromJson(o: JSONObject, base: LauncherSettings) = base.copy(
            accent = o.optInt("accent", base.accent),
            theme = enumOr(o.optString("theme"), base.theme),
            parallax = o.optBoolean("parallax", base.parallax),
            gradient = o.optBoolean("gradient", base.gradient),
            gradientFrom = o.optInt("gradientFrom", base.gradientFrom),
            gradientTo = o.optInt("gradientTo", base.gradientTo),
            gradientStyle = enumOr(o.optString("gradientStyle"), base.gradientStyle),
            gradientSeed = o.optInt("gradientSeed", base.gradientSeed),
            gradientRandomPerDay = o.optInt("gradientRandomPerDay", base.gradientRandomPerDay).coerceIn(0, 24),
            iconStyle = enumOr(o.optString("iconStyle"), base.iconStyle),
        )

        private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
            name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
    }
}
