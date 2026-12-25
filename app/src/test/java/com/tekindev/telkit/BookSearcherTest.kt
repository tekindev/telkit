package com.tekindev.telkit

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import com.tekindev.telkit.domain.reader.BookSearcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookSearcherTest {
    private val sampleBook = ParsedBook(
        title = "Deneme",
        author = "Yazar",
        format = BookFormat.EPUB,
        chapters = listOf(
            BookChapter(
                index = 0,
                title = "Bölüm 1",
                blocks = listOf(
                    ContentBlock.Heading(1, "Şafak Vakti"),
                    ContentBlock.Paragraph("İstanbul sabahında martılar uçuşuyordu ve şafak yavaşça söküyordu."),
                ),
            ),
            BookChapter(
                index = 1,
                title = "Bölüm 2",
                blocks = listOf(
                    ContentBlock.Quote("Her istanbul akşamı yeni bir hikaye taşır."),
                ),
            ),
        ),
    )

    @Test
    fun findsTurkishCaseInsensitiveMatchesAcrossChapters() {
        val results = BookSearcher.search(sampleBook, "istanbul")
        assertEquals(2, results.size)
        assertEquals(0, results[0].chapterIndex)
        assertEquals(1, results[0].blockIndex)
        assertEquals(1, results[1].chapterIndex)
        assertEquals(0, results[1].blockIndex)
    }

    @Test
    fun extractsSnippetWithAccurateMatchBounds() {
        val results = BookSearcher.search(sampleBook, "şafak")
        assertEquals(2, results.size)
        results.forEach { match ->
            val extracted = match.snippet.substring(
                match.matchStartInSnippet,
                match.matchStartInSnippet + match.matchLength,
            )
            assertEquals("şafak", extracted.lowercase(java.util.Locale("tr", "TR")))
        }
    }

    @Test
    fun ignoresShortOrBlankQueries() {
        assertTrue(BookSearcher.search(sampleBook, "").isEmpty())
        assertTrue(BookSearcher.search(sampleBook, " ").isEmpty())
        assertTrue(BookSearcher.search(sampleBook, "a").isEmpty())
    }
}
