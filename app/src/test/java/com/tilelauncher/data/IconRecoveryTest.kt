package com.tilelauncher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class IconRecoveryTest {

    private val saved = mutableListOf<String>()

    private fun recover(failed: Boolean, copy: String?) = recoverIcon("fresh", failed, { saved += it }, { copy })

    @Test
    fun successfulReadIsKeptAndSaved() {
        assertEquals("fresh", recover(failed = false, copy = "old"))
        assertEquals(listOf("fresh"), saved)
    }

    @Test
    fun failedReadUsesCopyAndSavesNothing() {
        assertEquals("old", recover(failed = true, copy = "old"))
        assertEquals(emptyList<String>(), saved)
    }

    @Test
    fun failedReadWithoutCopyShowsWhatAndroidGaveAndSavesNothing() {
        assertEquals("fresh", recover(failed = true, copy = null))
        assertEquals(emptyList<String>(), saved)
    }
}
