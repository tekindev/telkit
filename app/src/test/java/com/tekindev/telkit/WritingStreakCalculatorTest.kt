package com.tekindev.telkit

import com.tekindev.telkit.data.local.WritingSessionEntity
import com.tekindev.telkit.domain.writing.WritingStreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WritingStreakCalculatorTest {
    private val today = LocalDate.of(2026, 12, 26)

    @Test
    fun calculate_emptySessions() {
        val summary = WritingStreakCalculator.calculate(emptyList(), dailyGoal = 500, today = today)
        assertEquals(0, summary.todayWords)
        assertEquals(500, summary.dailyGoal)
        assertEquals(0, summary.totalWordsWritten)
        assertEquals(0, summary.streakDays)
        assertEquals(0f, summary.progressFraction, 0.001f)
    }

    @Test
    fun calculate_consecutiveDaysAndGoalClamping() {
        val sessions = listOf(
            session(1L, today, 300),
            session(2L, today, 400),
            session(1L, today.minusDays(1), 250),
            session(1L, today.minusDays(2), 100),
            session(1L, today.minusDays(4), 900), // gap breaks streak
        )
        val summary = WritingStreakCalculator.calculate(sessions, dailyGoal = 500, today = today)
        assertEquals(700, summary.todayWords)
        assertEquals(1950, summary.totalWordsWritten)
        assertEquals(3, summary.streakDays)
        assertEquals(1f, summary.progressFraction, 0.001f)
    }

    @Test
    fun calculate_yesterdayActiveKeepsStreakAlive() {
        val sessions = listOf(
            session(1L, today.minusDays(1), 200),
            session(1L, today.minusDays(2), 150),
        )
        val summary = WritingStreakCalculator.calculate(sessions, dailyGoal = 500, today = today)
        assertEquals(0, summary.todayWords)
        assertEquals(2, summary.streakDays)
    }

    @Test
    fun calculate_brokenStreakReturnsZero() {
        val sessions = listOf(
            session(1L, today.minusDays(3), 500),
        )
        val summary = WritingStreakCalculator.calculate(sessions, dailyGoal = 500, today = today)
        assertEquals(0, summary.streakDays)
    }

    private fun session(bookId: Long, date: LocalDate, words: Int) = WritingSessionEntity(
        draftBookId = bookId,
        dateIso = date.toString(),
        wordsWritten = words,
        updatedAt = 0L,
    )
}
