package com.tekindev.telkit.data.preferences

import android.content.Context
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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
    CURSIVE("Klasik", FontFamily.Cursive),
    ;

    companion object {
        fun fromName(value: String?): ReaderFontFamily =
            entries.firstOrNull { it.name == value } ?: SERIF
    }
}

enum class ReaderFontWeight(
    val displayName: String,
    val composeWeight: FontWeight,
) {
    LIGHT("İnce", FontWeight.Light),
    NORMAL("Normal", FontWeight.Normal),
    MEDIUM("Orta", FontWeight.Medium),
    SEMIBOLD("Kalın", FontWeight.SemiBold),
    ;

    companion object {
        fun fromName(value: String?): ReaderFontWeight =
            entries.firstOrNull { it.name == value } ?: NORMAL
    }
}

enum class ReaderTextAlign(
    val displayName: String,
    val composeAlign: TextAlign,
) {
    START("Sola Yaslı", TextAlign.Start),
    JUSTIFY("İki Yana", TextAlign.Justify),
    CENTER("Ortala", TextAlign.Center),
    ;

    companion object {
        fun fromName(value: String?): ReaderTextAlign =
            entries.firstOrNull { it.name == value } ?: START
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
    val paragraphSpacingDp: Int = 14,
    val letterSpacingSp: Float = 0f,
    val horizontalMarginDp: Int = 22,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.SERIF,
    val fontWeight: ReaderFontWeight = ReaderFontWeight.NORMAL,
    val textAlign: ReaderTextAlign = ReaderTextAlign.START,
    val firstLineIndent: Boolean = false,
    val keepScreenOn: Boolean = false,
    val readingMode: ReadingMode = ReadingMode.PAGED,
)

class ReaderPreferences(private val context: Context) {
    val settings: Flow<ReaderSettings> = context.readerDataStore.data.map { prefs ->
        ReaderSettings(
            fontSizeSp = (prefs[KEY_FONT_SIZE] ?: 18f).coerceIn(MIN_FONT_SIZE, MAX_FONT_SIZE),
            lineHeightMultiplier = (prefs[KEY_LINE_HEIGHT] ?: 1.6f)
                .coerceIn(MIN_LINE_HEIGHT, MAX_LINE_HEIGHT),
            paragraphSpacingDp = (prefs[KEY_PARAGRAPH_SPACING] ?: 14)
                .coerceIn(MIN_PARAGRAPH_SPACING, MAX_PARAGRAPH_SPACING),
            letterSpacingSp = (prefs[KEY_LETTER_SPACING] ?: 0f)
                .coerceIn(MIN_LETTER_SPACING, MAX_LETTER_SPACING),
            horizontalMarginDp = (prefs[KEY_MARGIN_DP] ?: 22)
                .coerceIn(MIN_MARGIN_DP, MAX_MARGIN_DP),
            fontFamily = ReaderFontFamily.fromName(prefs[KEY_FONT_FAMILY]),
            fontWeight = ReaderFontWeight.fromName(prefs[KEY_FONT_WEIGHT]),
            textAlign = ReaderTextAlign.fromName(prefs[KEY_TEXT_ALIGN]),
            firstLineIndent = prefs[KEY_FIRST_LINE_INDENT] ?: false,
            keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: false,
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

    suspend fun setParagraphSpacing(dp: Int) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_PARAGRAPH_SPACING] = dp.coerceIn(MIN_PARAGRAPH_SPACING, MAX_PARAGRAPH_SPACING)
        }
    }

    suspend fun setLetterSpacing(sp: Float) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_LETTER_SPACING] = sp.coerceIn(MIN_LETTER_SPACING, MAX_LETTER_SPACING)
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

    suspend fun setFontWeight(weight: ReaderFontWeight) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_FONT_WEIGHT] = weight.name
        }
    }

    suspend fun setTextAlign(align: ReaderTextAlign) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_TEXT_ALIGN] = align.name
        }
    }

    suspend fun setFirstLineIndent(enabled: Boolean) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_FIRST_LINE_INDENT] = enabled
        }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun setReadingMode(mode: ReadingMode) {
        context.readerDataStore.edit { prefs ->
            prefs[KEY_READING_MODE] = mode.name
        }
    }

    suspend fun resetToDefaults() {
        context.readerDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    companion object {
        const val MIN_FONT_SIZE = 12f
        const val MAX_FONT_SIZE = 34f
        const val MIN_LINE_HEIGHT = 1.1f
        const val MAX_LINE_HEIGHT = 2.4f
        const val MIN_PARAGRAPH_SPACING = 6
        const val MAX_PARAGRAPH_SPACING = 32
        const val MIN_LETTER_SPACING = -0.5f
        const val MAX_LETTER_SPACING = 2.5f
        const val MIN_MARGIN_DP = 8
        const val MAX_MARGIN_DP = 40

        private val KEY_FONT_SIZE = floatPreferencesKey("font_size_sp")
        private val KEY_LINE_HEIGHT = floatPreferencesKey("line_height_multiplier")
        private val KEY_PARAGRAPH_SPACING = intPreferencesKey("paragraph_spacing_dp")
        private val KEY_LETTER_SPACING = floatPreferencesKey("letter_spacing_sp")
        private val KEY_MARGIN_DP = intPreferencesKey("horizontal_margin_dp")
        private val KEY_FONT_FAMILY = stringPreferencesKey("font_family")
        private val KEY_FONT_WEIGHT = stringPreferencesKey("font_weight")
        private val KEY_TEXT_ALIGN = stringPreferencesKey("text_align")
        private val KEY_FIRST_LINE_INDENT = booleanPreferencesKey("first_line_indent")
        private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        private val KEY_READING_MODE = stringPreferencesKey("reading_mode")
    }
}
