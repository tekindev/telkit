package com.tekindev.telkit.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.writingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "writing_preferences",
)

class WritingPreferences(private val context: Context) {
    val dailyWordGoal: Flow<Int> = context.writingDataStore.data.map { prefs ->
        (prefs[KEY_DAILY_WORD_GOAL] ?: DEFAULT_DAILY_WORD_GOAL)
            .coerceIn(MIN_DAILY_WORD_GOAL, MAX_DAILY_WORD_GOAL)
    }

    suspend fun setDailyWordGoal(goal: Int) {
        context.writingDataStore.edit { prefs ->
            prefs[KEY_DAILY_WORD_GOAL] = goal.coerceIn(MIN_DAILY_WORD_GOAL, MAX_DAILY_WORD_GOAL)
        }
    }

    companion object {
        const val DEFAULT_DAILY_WORD_GOAL = 500
        const val MIN_DAILY_WORD_GOAL = 50
        const val MAX_DAILY_WORD_GOAL = 10_000
        private val KEY_DAILY_WORD_GOAL = intPreferencesKey("daily_word_goal")
    }
}
