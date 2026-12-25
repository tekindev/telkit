package com.tekindev.telkit

import com.tekindev.telkit.data.cache.ParsedBookCache
import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ParsedBookCacheTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun roundTripsParsedBookAndDeletesCleanly() {
        val dir = tempFolder.newFolder("files")
        val original = ParsedBook(
            title = "Gerçek Kendiliği Ararken",
            author = "James F. Masterson",
            format = BookFormat.PDF,
            chapters = listOf(
                BookChapter(
                    index = 0,
                    title = "Bölüm 1",
                    blocks = listOf(
                        ContentBlock.Heading(1, "Giriş"),
                        ContentBlock.Paragraph("İlk paragraf Türkçe karakterlerle: ığüşöçİĞÜŞÖÇ."),
                        ContentBlock.Quote("Önemli alıntı."),
                    ),
                ),
            ),
        )

        ParsedBookCache.save(dir, 42L, original)
        val loaded = ParsedBookCache.load(dir, 42L)
        assertNotNull(loaded)
        assertEquals(original.title, loaded?.title)
        assertEquals(original.author, loaded?.author)
        assertEquals(original.format, loaded?.format)
        assertEquals(original.chapters, loaded?.chapters)

        ParsedBookCache.delete(dir, 42L)
        assertNull(ParsedBookCache.load(dir, 42L))
    }
}
