package com.tekindev.telkit

import com.tekindev.telkit.data.preferences.SleepTimerOption
import com.tekindev.telkit.data.preferences.TtsPreferences
import com.tekindev.telkit.data.preferences.TtsSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsSettingsTest {
    @Test
    fun defaultsUse19PercentPitchAndAverageSpeed() {
        val defaults = TtsSettings()
        assertEquals(19, TtsPreferences.DEFAULT_PITCH_PERCENT)
        assertEquals(19, defaults.pitchPercent)
        assertEquals(1.0f, defaults.speechRate, 0.001f)
        assertEquals(SleepTimerOption.OFF, defaults.defaultSleepTimer)
    }

    @Test
    fun androidPitchMappingIsBoundedAndNatural() {
        val low = TtsSettings(pitchPercent = -10).androidPitch()
        val defaultPitch = TtsSettings(pitchPercent = 19).androidPitch()
        val high = TtsSettings(pitchPercent = 150).androidPitch()

        assertEquals(0.6f, low, 0.001f)
        assertEquals(0.866f, defaultPitch, 0.01f)
        assertEquals(2.0f, high, 0.001f)
        assertTrue(defaultPitch in 0.7f..1.1f)
    }

    @Test
    fun sleepTimerCyclesThrough15_30_60Minutes() {
        assertEquals(SleepTimerOption.MIN_15, SleepTimerOption.OFF.next())
        assertEquals(SleepTimerOption.MIN_30, SleepTimerOption.MIN_15.next())
        assertEquals(SleepTimerOption.MIN_60, SleepTimerOption.MIN_30.next())
        assertEquals(SleepTimerOption.OFF, SleepTimerOption.MIN_60.next())
    }
}
