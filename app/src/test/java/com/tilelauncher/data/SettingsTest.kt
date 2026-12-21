package com.tilelauncher.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {

    @Test
    fun gradientTravelsInBackups() {
        val s = LauncherSettings(gradient = true, gradientFrom = 1, gradientTo = 2, gradientVertical = false)
        val back = SettingsRepository.fromJson(JSONObject(SettingsRepository.toJson(s).toString()), LauncherSettings())
        assertEquals(s, back)
    }

    @Test
    fun oldBackupKeepsCurrentGradient() {
        val base = LauncherSettings(gradient = true, gradientFrom = 1, gradientTo = 2, gradientVertical = false)
        assertEquals(base, SettingsRepository.fromJson(JSONObject("""{"accent": ${base.accent}}"""), base))
    }
}
