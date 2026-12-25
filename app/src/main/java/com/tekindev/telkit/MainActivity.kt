package com.tekindev.telkit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tekindev.telkit.data.preferences.ThemePreferences
import com.tekindev.telkit.ui.TelkitApp
import com.tekindev.telkit.ui.theme.AppThemeMode
import com.tekindev.telkit.ui.theme.TelkitTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val themePreferences = ThemePreferences(applicationContext)

        setContent {
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle(
                initialValue = AppThemeMode.LIGHT,
            )

            TelkitTheme(themeMode = themeMode) {
                TelkitApp(
                    themeMode = themeMode,
                    onThemeModeChange = { newMode ->
                        lifecycleScope.launch {
                            themePreferences.setThemeMode(newMode)
                        }
                    },
                )
            }
        }
    }
}
