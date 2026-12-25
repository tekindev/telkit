package com.tekindev.telkit

import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.domain.library.LibraryFilter
import com.tekindev.telkit.domain.library.LibrarySort
import com.tekindev.telkit.domain.library.ShelfFilter
import com.tekindev.telkit.domain.model.BookFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryFilterTest {
    private val books = listOf(
        BookEntity(
            id = 1,
            title = "Çalıkuşu",
            author = "Reşat Nuri Güntekin",
            format = BookFormat.EPUB.name,
            filePath = "a.epub",
            totalChapters = 10,
            progressPercent = 80,
            fileSizeBytes = 1000,
            addedAt = 100L,
            lastOpenedAt = 500L,
            isFavorite = true,
            shelf = BookEntity.SHELF_READING,
        ),
        BookEntity(
            id = 2,
            title = "Atatürk",
            author = "İlber Ortaylı",
            format = BookFormat.PDF.name,
            filePath = "b.pdf",
            totalChapters = 5,
            progressPercent = 100,
            fileSizeBytes = 2000,
            addedAt = 300L,
            lastOpenedAt = 400L,
            isFavorite = false,
            shelf = BookEntity.SHELF_FINISHED,
        ),
        BookEntity(
            id = 3,
            title = "Denemeler",
            author = "Montaigne",
            format = BookFormat.DOCX.name,
            filePath = "c.docx",
            totalChapters = 8,
            progressPercent = 20,
            fileSizeBytes = 1500,
            addedAt = 200L,
            lastOpenedAt = null,
            isFavorite = true,
            shelf = BookEntity.SHELF_READING,
        ),
    )

    @Test
    fun filtersByShelfAndFormat() {
        assertEquals(
            listOf(1L, 3L),
            LibraryFilter.apply(books, "", ShelfFilter.FAVORITES, null, LibrarySort.TITLE_AZ).map { it.id },
        )
        assertEquals(
            listOf(2L),
            LibraryFilter.apply(books, "", ShelfFilter.FINISHED, null, LibrarySort.RECENT).map { it.id },
        )
        assertEquals(
            listOf(1L),
            LibraryFilter.apply(books, "", ShelfFilter.ALL, BookFormat.EPUB, LibrarySort.RECENT).map { it.id },
        )
    }

    @Test
    fun filtersWithTurkishCaseInsensitiveQuery() {
        val byAuthor = LibraryFilter.apply(books, "ilber", ShelfFilter.ALL, null, LibrarySort.RECENT)
        assertEquals(listOf(2L), byAuthor.map { it.id })

        val byTitle = LibraryFilter.apply(books, "çalıkuşu", ShelfFilter.ALL, null, LibrarySort.RECENT)
        assertEquals(listOf(1L), byTitle.map { it.id })
    }

    @Test
    fun sortsByAllModesCorrectly() {
        assertEquals(
            listOf(1L, 2L, 3L),
            LibraryFilter.apply(books, "", ShelfFilter.ALL, null, LibrarySort.RECENT).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L, 3L),
            LibraryFilter.apply(books, "", ShelfFilter.ALL, null, LibrarySort.PROGRESS).map { it.id },
        )
        assertEquals(
            listOf(2L, 3L, 1L),
            LibraryFilter.apply(books, "", ShelfFilter.ALL, null, LibrarySort.NEWEST).map { it.id },
        )
        assertEquals(
            listOf(2L, 1L, 3L),
            LibraryFilter.apply(books, "", ShelfFilter.ALL, null, LibrarySort.TITLE_AZ).map { it.id },
        )
    }
}
