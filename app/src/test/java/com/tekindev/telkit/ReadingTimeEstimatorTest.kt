package com.tekindev.telkit

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import com.tekindev.telkit.domain.reader.ReadingTimeEstimator
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingTimeEstimatorTest {
    private fun makeWords(count: Int): String =
        (1..count).joinToString(" ") { "kelime" }

    @Test
    fun estimatesChapterAndBookRemainingMinutes() {
        val book = ParsedBook(
            title = "Zaman Testi",
            author = "Yazar",
            format = BookFormat.EPUB,
            chapters = listOf(
                BookChapter(
                    index = 0,
                    title = "Bölüm 1",
                    blocks = listOf(
                        ContentBlock.Paragraph(makeWords(400)), // 2 min
                        ContentBlock.Paragraph(makeWords(600)), // 3 min
                    ),
                ),
                BookChapter(
                    index = 1,
                    title = "Bölüm 2",
                    blocks = listOf(
                        ContentBlock.Paragraph(makeWords(1000)), // 5 min
                    ),
                ),
            ),
        )

        assertEquals(5, ReadingTimeEstimator.estimateChapterRemainingMinutes(book, 0, 0))
        assertEquals(3, ReadingTimeEstimator.estimateChapterRemainingMinutes(book, 0, 1))
        assertEquals(10, ReadingTimeEstimator.estimateBookRemainingMinutes(book, 0, 0))
        assertEquals(8, ReadingTimeEstimator.estimateBookRemainingMinutes(book, 0, 1))
        assertEquals(5, ReadingTimeEstimator.estimateBookRemainingMinutes(book, 1, 0))
    }

    @Test
    fun formatsTurkishDurationsClearly() {
        assertEquals("< 1 dk", ReadingTimeEstimator.formatDurationTurkish(0))
        assertEquals("~5 dk", ReadingTimeEstimator.formatDurationTurkish(5))
        assertEquals("~1 sa", ReadingTimeEstimator.formatDurationTurkish(60))
        assertEquals("~2 sa 15 dk", ReadingTimeEstimator.formatDurationTurkish(135))
    }
}
