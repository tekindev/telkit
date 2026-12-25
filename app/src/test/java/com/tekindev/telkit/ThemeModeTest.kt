package com.tekindev.telkit

import com.tekindev.telkit.ui.theme.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {
    @Test
    fun containsAllFourThemeModes() {
        assertEquals(
            listOf(
                AppThemeMode.LIGHT,
                AppThemeMode.DARK,
                AppThemeMode.SEPIA,
                AppThemeMode.HIGH_CONTRAST,
            ),
            AppThemeMode.entries,
        )
    }

    @Test
    fun fromNameResolvesKnownValuesAndFallsBackToLight() {
        assertEquals(AppThemeMode.DARK, AppThemeMode.fromName("DARK"))
        assertEquals(AppThemeMode.SEPIA, AppThemeMode.fromName("SEPIA"))
        assertEquals(AppThemeMode.HIGH_CONTRAST, AppThemeMode.fromName("HIGH_CONTRAST"))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromName(null))
        assertEquals(AppThemeMode.LIGHT, AppThemeMode.fromName("UNKNOWN"))
    }
}
