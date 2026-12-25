package com.tekindev.telkit.data.preferences

import android.content.Context
import androidx.compose.ui.text.font.FontFamily
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reader_preferences",
)

enum class ReaderFontFamily(
    val displayName: String,
    val composeFont: FontFamily,
) {
    SERIF("Serif", FontFamily.Serif),
    SANS("Sans", FontFamily.SansSerif),
    MONO("Eşit Aralıklı", FontFamily.Monospace),
    ;

    companion object {
        fun fromName(value: String?): ReaderFontFamily =
            entries.firstOrNull { it.name == value } ?: SERIF
    }
}

enum class ReadingMode(
    val displayName: String,
) {
    PAGED("Sayfa Sayfa"),
    SCROLL("Dikey Akış"),
    ;

    companion object {
        fun fromName(value: String?): ReadingMode =
            entries.firstOrNull { it.name == value } ?: PAGED
    }
}

data class ReaderSettings(
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.6f,
    val horizontalMarginDp: Int = 22,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val readingMode: ReadingMode = ReadingMode.PAGED,
)

class ReaderPreferences(private val context: Context) {
    val settings: Flow<ReaderSettings> = context.readerDataStore.data.map { prefs ->
        ReaderSettings(
            fontSizeSp = (prefs[KEY_FONT_SIZE] ?: 18f).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE),
            lineHeightMultiplier = (prefs[KEY_LINE_HEIGHT] ?: 1.6f)
                .coerceIn(MIN_LINE_HEIGHT, MAX_LINE_HEIGHT),
            horizontalMarginDp = (prefs[KEY_MARGIN_DP] ?: 22)
                .coerceIn(MIN_MARGIN_DP, MAX_MARGIN_DP),
            fontFamily = ReaderFontFamily.fromName(prefs[KEY_FONT_FAMILY]),
            readingMode = ReadingMode.fromName(prefs[KEY_READING_MODE]),
        )
    }

    suspend fun setFontSize(sp: Float) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_FONT_SIZE] = sp.coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE)
        }
    }

    suspend fun setLineHeight(multiplier: Float) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_LINE_HEIGHT] = multiplier.coerceIn(MIN_LINE_HEIGHT, MAX_LINE_HEIGHT)
        }
    }

    suspend fun setHorizontalMargin(dp: Int) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_MARGIN_DP] = dp.coerceIn(MIN_MARGIN_DP, MAX_MARGIN_DP)
        }
    }

    suspend fun setFontFamily(family: ReaderFontFamily) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_FONT_FAMILY] = family.name
        }
    }

    suspend fun setReadingMode(mode: ReadingMode) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_READING_MODE] = mode.name
        }
    }

    companion object {
        const val MIN_FONT_SIZE = 14f
        const val MAX_FONT_SIZE = 32f
        const val MIN_LINE_HEIGHT = 1.2f
        const val MAX_LINE_HEIGHT = 2.0f
        const val MIN_MARGIN_DP = 12
        const val MAX_MARGIN_DP = 36

        private val KEY_FONT_SIZE = floatPreferencesKey("font_size_sp")
        private val KEY_LINE_HEIGHT = floatPreferencesKey("line_height_multiplier")
        private val KEY_MARGIN_DP = intPreferencesKey("horizontal_margin_dp")
        private val KEY_FONT_FAMILY = stringPreferencesKey("font_family")
        private val KEY_READING_MODE = stringPreferencesKey("reading_mode")
    }
}
