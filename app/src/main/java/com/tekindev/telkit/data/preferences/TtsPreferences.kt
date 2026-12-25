package com.tekindev.telkit.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ttsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tts_preferences",
)

enum class SleepTimerOption(
    val minutes: Int,
    val displayName: String,
) {
    OFF(0, "Kapalı"),
    MIN_15(15, "15 dk"),
    MIN_30(30, "30 dk"),
    MIN_60(60, "60 dk"),
    ;

    fun next(): SleepTimerOption {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromMinutes(value: Int?): SleepTimerOption =
            entries.firstOrNull { it.minutes == value } ?: OFF
    }
}

data class TtsSettings(
    val pitchPercent: Int = TtsPreferences.DEFAULT_PITCH_PERCENT,
    val speechRate: Float = TtsPreferences.DEFAULT_SPEECH_RATE,
    val voiceName: String? = null,
    val defaultSleepTimer: SleepTimerOption = SleepTimerOption.OFF,
) {
    /**
     * Maps 0..100% pitch into Android TextToSpeech's natural pitch range [0.6f..2.0f].
     * Default 19% produces ~0.87f for a warm, calm reading tone.
     */
    fun androidPitch(): Float =
        0.6f + (pitchPercent.coerceIn(0, 100) / 100f) * 1.4f
}

class TtsPreferences(private val context: Context) {
    val settings: Flow<TtsSettings> = context.ttsDataStore.data.map { prefs ->
        TtsSettings(
            pitchPercent = (prefs[KEY_PITCH_PERCENT] ?: DEFAULT_PITCH_PERCENT).coerceIn(0, 100),
            speechRate = (prefs[KEY_SPEECH_RATE] ?: DEFAULT_SPEECH_RATE)
                .coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE),
            voiceName = prefs[KEY_VOICE_NAME]?.takeIf { it.isNotBlank() },
            defaultSleepTimer = SleepTimerOption.fromMinutes(prefs[KEY_SLEEP_TIMER_MINUTES]),
        )
    }

    suspend fun setPitchPercent(percent: Int) {
        context.ttsDataStore.edit { prefs ->
            prefs[KEY_PITCH_PERCENT] = percent.coerceIn(0, 100)
        }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.ttsDataStore.edit { prefs ->
            prefs[KEY_SPEECH_RATE] = rate.coerceIn(MIN_SPEECH_RATE, MAX_SPEECH_RATE)
        }
    }

    suspend fun setVoiceName(voiceName: String?) {
        context.ttsDataStore.edit { prefs ->
            if (voiceName.isNullOrBlank()) {
                prefs.remove(KEY_VOICE_NAME)
            } else {
                prefs[KEY_VOICE_NAME] = voiceName
            }
        }
    }

    suspend fun setDefaultSleepTimer(option: SleepTimerOption) {
        context.ttsDataStore.edit { prefs ->
            prefs[KEY_SLEEP_TIMER_MINUTES] = option.minutes
        }
    }

    suspend fun resetToDefaults() {
        context.ttsDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    companion object {
        const val DEFAULT_PITCH_PERCENT = 19
        const val DEFAULT_SPEECH_RATE = 1.0f
        const val MIN_SPEECH_RATE = 0.5f
        const val MAX_SPEECH_RATE = 2.5f

        private val KEY_PITCH_PERCENT = intPreferencesKey("pitch_percent")
        private val KEY_SPEECH_RATE = floatPreferencesKey("speech_rate")
        private val KEY_VOICE_NAME = stringPreferencesKey("voice_name")
        private val KEY_SLEEP_TIMER_MINUTES = intPreferencesKey("sleep_timer_minutes")
    }
}
