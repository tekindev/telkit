package com.tekindev.telkit.domain.stats

import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.data.local.ReadingSessionEntity
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

data class DailyReadingPoint(
    val dateIso: String,
    val dayLabel: String,
    val minutes: Int,
)

data class BookReadingStat(
    val bookId: Long,
    val title: String,
    val minutes: Int,
    val progressPercent: Int,
    val isFinished: Boolean,
)

data class ReadingStatsSummary(
    val todayMinutes: Int,
    val totalMinutes: Int,
    val averageDailyMinutes: Int,
    val currentStreakDays: Int,
    val totalBooks: Int,
    val finishedBooks: Int,
    val averageCompletionPercent: Int,
    val last7Days: List<DailyReadingPoint>,
    val bookStats: List<BookReadingStat>,
)

object ReadingStatsCalculator {
    fun calculate(
        sessions: List<ReadingSessionEntity>,
        books: List<BookEntity>,
        today: LocalDate = LocalDate.now(),
    ): ReadingStatsSummary {
        val secondsByDate = sessions.groupBy { it.dateIso }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        val todayIso = today.toString()
        val todaySeconds = secondsByDate[todayIso] ?: 0L
        val totalSeconds = sessions.sumOf { it.durationSeconds }

        val activeDates = secondsByDate.filter { it.value > 0L }.keys
        val averageDailyMinutes = if (activeDates.isEmpty()) {
            0
        } else {
            ((totalSeconds / 60.0) / activeDates.size.toDouble()).roundToInt()
        }

        // Streak counts consecutive days with reading ending today (or yesterday if not read yet today)
        var streak = 0
        var cursor = if ((secondsByDate[todayIso] ?: 0L) > 0L) today else today.minusDays(1)
        while ((secondsByDate[cursor.toString()] ?: 0L) > 0L) {
            streak++
            cursor = cursor.minusDays(1)
        }

        val last7Days = (6 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val iso = date.toString()
            val secs = secondsByDate[iso] ?: 0L
            DailyReadingPoint(
                dateIso = iso,
                dayLabel = turkishShortDay(date.dayOfWeek),
                minutes = (secs / 60L).toInt(),
            )
        }

        val finishedBooks = books.count {
            it.shelf == BookEntity.SHELF_FINISHED || it.progressPercent >= 100
        }
        val averageCompletionPercent = if (books.isEmpty()) {
            0
        } else {
            books.map { it.progressPercent }.average().roundToInt()
        }

        val secondsByBook = sessions.groupBy { it.bookId }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }

        val bookStats = books.map { book ->
            val secs = secondsByBook[book.id] ?: 0L
            BookReadingStat(
                bookId = book.id,
                title = book.title,
                minutes = (secs / 60L).toInt(),
                progressPercent = book.progressPercent,
                isFinished = book.shelf == BookEntity.SHELF_FINISHED || book.progressPercent >= 100,
            )
        }.sortedWith(compareByDescending<BookReadingStat> { it.minutes }.thenByDescending { it.progressPercent })

        return ReadingStatsSummary(
            todayMinutes = (todaySeconds / 60L).toInt(),
            totalMinutes = (totalSeconds / 60L).toInt(),
            averageDailyMinutes = averageDailyMinutes,
            currentStreakDays = streak,
            totalBooks = books.size,
            finishedBooks = finishedBooks,
            averageCompletionPercent = averageCompletionPercent,
            last7Days = last7Days,
            bookStats = bookStats,
        )
    }

    private fun turkishShortDay(day: DayOfWeek): String = when (day) {
        DayOfWeek.MONDAY -> "Pzt"
        DayOfWeek.TUESDAY -> "Sal"
        DayOfWeek.WEDNESDAY -> "Çar"
        DayOfWeek.THURSDAY -> "Per"
        DayOfWeek.FRIDAY -> "Cum"
        DayOfWeek.SATURDAY -> "Cmt"
        DayOfWeek.SUNDAY -> "Paz"
    }
}
