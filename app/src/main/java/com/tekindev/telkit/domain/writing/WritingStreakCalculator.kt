package com.tekindev.telkit.domain.writing

import com.tekindev.telkit.data.local.WritingSessionEntity
import java.time.LocalDate

data class WritingGoalSummary(
    val todayWords: Int,
    val dailyGoal: Int,
    val totalWordsWritten: Int,
    val streakDays: Int,
    val progressFraction: Float,
)

object WritingStreakCalculator {
    fun calculate(
        sessions: List<WritingSessionEntity>,
        dailyGoal: Int,
        today: LocalDate = LocalDate.now(),
    ): WritingGoalSummary {
        val safeGoal = dailyGoal.coerceAtLeast(1)
        val totalsByDate = sessions
            .groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { it.wordsWritten.coerceAtLeast(0) } }

        val todayWords = totalsByDate[today.toString()] ?: 0
        val totalWordsWritten = totalsByDate.values.sum()
        val activeDays = totalsByDate
            .filterValues { it > 0 }
            .keys
            .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .toSet()

        val streakDays = computeStreak(activeDays, today)
        val progress = (todayWords.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)

        return WritingGoalSummary(
            todayWords = todayWords,
            dailyGoal = safeGoal,
            totalWordsWritten = totalWordsWritten,
            streakDays = streakDays,
            progressFraction = progress,
        )
    }

    private fun computeStreak(activeDays: Set<LocalDate>, today: LocalDate): Int {
        if (activeDays.isEmpty()) return 0
        var cursor = when {
            today in activeDays -> today
            today.minusDays(1) in activeDays -> today.minusDays(1)
            else -> return 0
        }
        var streak = 0
        while (cursor in activeDays) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }
}
