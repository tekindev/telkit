package com.tekindev.telkit

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import com.tekindev.telkit.domain.reader.BookPaginator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookPaginatorTest {
    private fun sampleBook(): ParsedBook {
        val longParagraph = "Bu bir örnek okuma paragrafıdır. ".repeat(14).trim()
        return ParsedBook(
            title = "Test Kitap",
            author = "Yazar",
            format = BookFormat.TXT,
            chapters = listOf(
                BookChapter(
                    index = 0,
                    title = "Bölüm 1",
                    blocks = listOf(
                        ContentBlock.Heading(1, "Bölüm 1"),
                        ContentBlock.Paragraph(longParagraph),
                        ContentBlock.Paragraph(longParagraph),
                        ContentBlock.Paragraph(longParagraph),
                        ContentBlock.Paragraph(longParagraph),
                    ),
                ),
                BookChapter(
                    index = 1,
                    title = "Bölüm 2",
                    blocks = listOf(
                        ContentBlock.Heading(1, "Bölüm 2"),
                        ContentBlock.Paragraph("İkinci bölüm kısa metin."),
                    ),
                ),
            ),
        )
    }

    @Test
    fun startsEachChapterOnNewPage() {
        val book = sampleBook()
        val pages = BookPaginator.paginate(book, 18f, 1.6f, 22)
        val ch2Start = pages.first { it.chapterIndex == 1 }
        assertEquals(0, ch2Start.blocks.first().blockIndex)
    }

    @Test
    fun largerFontCreatesEqualOrMorePages() {
        val book = sampleBook()
        val smallPages = BookPaginator.paginate(book, 14f, 1.4f, 16)
        val largePages = BookPaginator.paginate(book, 28f, 1.8f, 28)
        assertTrue(largePages.size >= smallPages.size)
    }

    @Test
    fun findPageIndexMapsChapterAndBlockAccurately() {
        val book = sampleBook()
        val pages = BookPaginator.paginate(book, 22f, 1.7f, 22)
        val expectedCh1Block3 = pages.indexOfFirst { p ->
            p.chapterIndex == 0 && p.blocks.any { it.blockIndex == 3 }
        }
        assertTrue(expectedCh1Block3 >= 0)
        assertEquals(expectedCh1Block3, BookPaginator.findPageIndex(pages, chapterIndex = 0, blockIndex = 3))

        val ch2Page = BookPaginator.findPageIndex(pages, chapterIndex = 1, blockIndex = 0)
        assertEquals(1, pages[ch2Page].chapterIndex)
    }
}
