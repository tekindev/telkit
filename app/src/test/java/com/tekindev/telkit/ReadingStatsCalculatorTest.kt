package com.tekindev.telkit

import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.data.local.ReadingSessionEntity
import com.tekindev.telkit.domain.stats.ReadingStatsCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReadingStatsCalculatorTest {
    @Test
    fun computesTodayTotalAverageStreakAnd7DayChart() {
        val today = LocalDate.of(2026, 12, 25)
        val sessions = listOf(
            ReadingSessionEntity(id = 1, bookId = 1, dateIso = today.toString(), durationSeconds = 1800, updatedAt = 1), // 30m
            ReadingSessionEntity(id = 2, bookId = 1, dateIso = today.minusDays(1).toString(), durationSeconds = 1200, updatedAt = 1), // 20m
            ReadingSessionEntity(id = 3, bookId = 2, dateIso = today.minusDays(2).toString(), durationSeconds = 600, updatedAt = 1), // 10m
        )
        val books = listOf(
            BookEntity(
                id = 1,
                title = "Kitap A",
                author = "Yazar",
                format = "EPUB",
                filePath = "a.epub",
                totalChapters = 10,
                progressPercent = 100,
                fileSizeBytes = 100,
                addedAt = 1,
                shelf = BookEntity.SHELF_FINISHED,
            ),
            BookEntity(
                id = 2,
                title = "Kitap B",
                author = "Yazar",
                format = "PDF",
                filePath = "b.pdf",
                totalChapters = 10,
                progressPercent = 50,
                fileSizeBytes = 100,
                addedAt = 1,
                shelf = BookEntity.SHELF_READING,
            ),
        )

        val stats = ReadingStatsCalculator.calculate(sessions, books, today)
        assertEquals(30, stats.todayMinutes)
        assertEquals(60, stats.totalMinutes)
        assertEquals(20, stats.averageDailyMinutes)
        assertEquals(3, stats.currentStreakDays)
        assertEquals(2, stats.totalBooks)
        assertEquals(1, stats.finishedBooks)
        assertEquals(75, stats.averageCompletionPercent)
        assertEquals(7, stats.last7Days.size)
        assertEquals(30, stats.last7Days.last().minutes)
        assertEquals(1L, stats.bookStats.first().bookId)
    }

    @Test
    fun resetsStreakWhenGapExists() {
        val today = LocalDate.of(2026, 12, 25)
        val sessions = listOf(
            ReadingSessionEntity(id = 1, bookId = 1, dateIso = today.minusDays(3).toString(), durationSeconds = 600, updatedAt = 1),
        )
        val stats = ReadingStatsCalculator.calculate(sessions, emptyList(), today)
        assertEquals(0, stats.todayMinutes)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(10, stats.totalMinutes)
    }
}
