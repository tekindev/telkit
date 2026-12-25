package com.tekindev.telkit.domain.library

import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.domain.model.BookFormat
import java.text.Collator
import java.util.Locale

enum class ShelfFilter(val displayName: String) {
    ALL("Tümü"),
    FAVORITES("Favoriler"),
    READING("Okuyorum"),
    FINISHED("Bittiler"),
}

enum class LibrarySort(val displayName: String) {
    RECENT("Son Okunan"),
    TITLE_AZ("A–Z Başlık"),
    PROGRESS("İlerleme"),
    NEWEST("En Yeni"),
}

object LibraryFilter {
    private val TURKISH_LOCALE = Locale("tr", "TR")
    private val TURKISH_COLLATOR: Collator
        get() = Collator.getInstance(TURKISH_LOCALE).apply {
            strength = Collator.SECONDARY
        }

    fun apply(
        books: List<BookEntity>,
        query: String,
        shelf: ShelfFilter,
        format: BookFormat?,
        sort: LibrarySort,
    ): List<BookEntity> {
        val needle = query.trim().lowercase(TURKISH_LOCALE)

        val filtered = books.filter { book ->
            val matchesShelf = when (shelf) {
                ShelfFilter.ALL -> true
                ShelfFilter.FAVORITES -> book.isFavorite
                ShelfFilter.READING -> book.shelf != BookEntity.SHELF_FINISHED
                ShelfFilter.FINISHED -> book.shelf == BookEntity.SHELF_FINISHED
            }
            val matchesFormat = format == null ||
                BookFormat.fromStorageName(book.format) == format
            val matchesQuery = needle.isEmpty() ||
                book.title.lowercase(TURKISH_LOCALE).contains(needle) ||
                book.author.lowercase(TURKISH_LOCALE).contains(needle)

            matchesShelf && matchesFormat && matchesQuery
        }

        return when (sort) {
            LibrarySort.RECENT -> filtered.sortedByDescending { it.lastOpenedAt ?: it.addedAt }
            LibrarySort.TITLE_AZ -> {
                val collator = TURKISH_COLLATOR
                filtered.sortedWith { a, b -> collator.compare(a.title, b.title) }
            }
            LibrarySort.PROGRESS -> filtered.sortedByDescending { it.progressPercent }
            LibrarySort.NEWEST -> filtered.sortedByDescending { it.addedAt }
        }
    }
}
