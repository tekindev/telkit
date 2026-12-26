package com.tekindev.telkit

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tekindev.telkit.data.preferences.ThemePreferences
import com.tekindev.telkit.ui.TelkitApp
import com.tekindev.telkit.ui.theme.AppThemeMode
import com.tekindev.telkit.ui.theme.TelkitTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val incomingBookUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureIncomingBookUri(intent)

        val themePreferences = ThemePreferences(applicationContext)

        setContent {
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle(
                initialValue = AppThemeMode.LIGHT,
            )
            val pendingUri by incomingBookUri.collectAsStateWithLifecycle()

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
                    incomingBookUri = pendingUri,
                    onIncomingBookUriConsumed = { incomingBookUri.value = null },
                    onThemeModeChange = { newMode ->
                        lifecycleScope.launch {
                            themePreferences.setThemeMode(newMode)
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureIncomingBookUri(intent)
    }

    private fun captureIncomingBookUri(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { uri ->
                    incomingBookUri.value = uri
                }
            }
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)?.let { uri ->
                    incomingBookUri.value = uri
                }
            }
        }
    }
}
