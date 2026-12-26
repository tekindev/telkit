package com.tekindev.telkit.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query(
        """
        SELECT * FROM bookmarks
        WHERE bookId = :bookId
        ORDER BY chapterIndex ASC, blockIndex ASC, createdAt DESC
        """,
    )
    fun observeBookmarks(bookId: Long): Flow<List<BookmarkEntity>>

    @Query(
        """
        SELECT * FROM bookmarks
        WHERE bookId = :bookId
        ORDER BY chapterIndex ASC, blockIndex ASC
        """,
    )
    suspend fun getBookmarksOnce(bookId: Long): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks ORDER BY bookId ASC, chapterIndex ASC, blockIndex ASC")
    suspend fun getAllBookmarksOnce(): List<BookmarkEntity>

    @Insert
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    @Query(
        """
        DELETE FROM bookmarks
        WHERE bookId = :bookId AND chapterIndex = :chapterIndex AND blockIndex = :blockIndex
        """,
    )
    suspend fun deleteBookmarkAt(bookId: Long, chapterIndex: Int, blockIndex: Int)
}
