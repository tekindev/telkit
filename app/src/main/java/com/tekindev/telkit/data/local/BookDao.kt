package com.tekindev.telkit.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY COALESCE(lastOpenedAt, addedAt) DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: Long): BookEntity?

    @Insert
    suspend fun insertBook(book: BookEntity): Long

    @Query(
        """
        UPDATE books
        SET currentChapterIndex = :chapterIndex,
            currentBlockIndex = :blockIndex,
            progressPercent = :progressPercent,
            lastOpenedAt = :lastOpenedAt
        WHERE id = :bookId
        """,
    )
    suspend fun updateProgress(
        bookId: Long,
        chapterIndex: Int,
        blockIndex: Int,
        progressPercent: Int,
        lastOpenedAt: Long,
    )

    @Query(
        """
        UPDATE books
        SET coverColorIndex = :coverColorIndex,
            title = :customTitle
        WHERE id = :bookId
        """,
    )
    suspend fun updateCoverStyle(
        bookId: Long,
        coverColorIndex: Int,
        customTitle: String,
    )

    @Delete
    suspend fun deleteBook(book: BookEntity)
}
