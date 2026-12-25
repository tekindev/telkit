package com.tekindev.telkit

import com.tekindev.telkit.data.local.AnnotationEntity
import com.tekindev.telkit.data.local.BookmarkEntity
import com.tekindev.telkit.domain.export.AnnotatedBookExporter
import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.HighlightColor
import com.tekindev.telkit.domain.model.ParsedBook
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnotatedBookExporterTest {
    private val sampleBook = ParsedBook(
        title = "Örnek Kitap <Test>",
        author = "Yazar Adı",
        format = BookFormat.EPUB,
        chapters = listOf(
            BookChapter(
                index = 0,
                title = "Bölüm 1",
                blocks = listOf(
                    ContentBlock.Heading(1, "Bölüm 1"),
                    ContentBlock.Paragraph("Vurgulanan cümle burada <script>alert(1)</script>."),
                ),
            ),
        ),
    )

    private val sampleAnnotation = AnnotationEntity(
        id = 1,
        bookId = 1,
        chapterIndex = 0,
        blockIndex = 1,
        startOffset = 0,
        endOffset = 10,
        selectedText = "Vurgulanan cümle",
        noteText = "Bu çok önemli bir not.",
        highlightColor = HighlightColor.GREEN.name,
        createdAt = 1000L,
    )

    private val sampleBookmark = BookmarkEntity(
        id = 1,
        bookId = 1,
        chapterIndex = 0,
        blockIndex = 0,
        label = "Bölüm 1 başı",
        createdAt = 1000L,
    )

    @Test
    fun htmlExportEscapesContentAndIncludesNotesAndBookmarks() {
        val html = AnnotatedBookExporter.exportAsHtml(
            book = sampleBook,
            annotations = listOf(sampleAnnotation),
            bookmarks = listOf(sampleBookmark),
        )
        assertFalse(html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertTrue(html.contains("Not (Yeşil):"))
        assertTrue(html.contains("Bu çok önemli bir not."))
        assertTrue(html.contains("Bölüm 1 başı"))
        assertTrue(html.contains(HighlightColor.GREEN.cssBg))
    }

    @Test
    fun markdownExportIncludesHighlightsNotesAndBookmarks() {
        val md = AnnotatedBookExporter.exportAsMarkdown(
            book = sampleBook,
            annotations = listOf(sampleAnnotation),
            bookmarks = listOf(sampleBookmark),
        )
        assertTrue(md.contains("# Örnek Kitap <Test>"))
        assertTrue(md.contains("=="))
        assertTrue(md.contains("> **Not (Yeşil):** Bu çok önemli bir not."))
        assertTrue(md.contains("- Bölüm 1 başı"))
    }
}
