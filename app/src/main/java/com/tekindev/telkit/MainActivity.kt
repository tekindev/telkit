package com.tekindev.telkit

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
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

            DisposableEffect(themeMode) {
                val useDarkIcons =
                    themeMode == AppThemeMode.LIGHT || themeMode == AppThemeMode.SEPIA
                val barStyle = if (useDarkIcons) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
                onDispose {}
            }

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
