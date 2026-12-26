package com.tekindev.telkit.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class DraftBookWithStats(
    @Embedded val book: DraftBookEntity,
    val chapterCount: Int,
    val totalWords: Int,
)

@Dao
interface DraftDao {
    @Query(
        """
        SELECT b.*,
               COUNT(c.id) AS chapterCount,
               COALESCE(SUM(c.wordCount), 0) AS totalWords
        FROM draft_books b
        LEFT JOIN draft_chapters c ON c.draftBookId = b.id
        GROUP BY b.id
        ORDER BY b.updatedAt DESC
        """,
    )
    fun observeAllDraftBooksWithStats(): Flow<List<DraftBookWithStats>>

    @Query("SELECT * FROM draft_books WHERE id = :id LIMIT 1")
    fun observeDraftBook(id: Long): Flow<DraftBookEntity?>

    @Query("SELECT * FROM draft_books WHERE id = :id LIMIT 1")
    suspend fun getDraftBookById(id: Long): DraftBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraftBook(book: DraftBookEntity): Long

    @Update
    suspend fun updateDraftBook(book: DraftBookEntity)

    @Delete
    suspend fun deleteDraftBook(book: DraftBookEntity)

    @Query("UPDATE draft_books SET updatedAt = :updatedAt WHERE id = :bookId")
    suspend fun touchDraftBook(bookId: Long, updatedAt: Long)

    @Query("SELECT * FROM draft_chapters WHERE draftBookId = :draftBookId ORDER BY orderIndex ASC, id ASC")
    fun observeChapters(draftBookId: Long): Flow<List<DraftChapterEntity>>

    @Query("SELECT * FROM draft_chapters WHERE draftBookId = :draftBookId ORDER BY orderIndex ASC, id ASC")
    suspend fun getChaptersOnce(draftBookId: Long): List<DraftChapterEntity>

    @Query("SELECT * FROM draft_chapters WHERE id = :chapterId LIMIT 1")
    fun observeChapter(chapterId: Long): Flow<DraftChapterEntity?>

    @Query("SELECT * FROM draft_chapters WHERE id = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: Long): DraftChapterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapter(chapter: DraftChapterEntity): Long

    @Update
    suspend fun updateChapter(chapter: DraftChapterEntity)

    @Update
    suspend fun updateChapters(chapters: List<DraftChapterEntity>)

    @Delete
    suspend fun deleteChapter(chapter: DraftChapterEntity)

    @Query("DELETE FROM draft_chapters WHERE draftBookId = :draftBookId")
    suspend fun deleteChaptersForBook(draftBookId: Long)

    // --- Story Notes (Evren Defteri) ---
    @Query("SELECT * FROM story_notes WHERE draftBookId = :draftBookId ORDER BY updatedAt DESC, id DESC")
    fun observeStoryNotes(draftBookId: Long): Flow<List<StoryNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStoryNote(note: StoryNoteEntity): Long

    @Update
    suspend fun updateStoryNote(note: StoryNoteEntity)

    @Delete
    suspend fun deleteStoryNote(note: StoryNoteEntity)

    @Query("DELETE FROM story_notes WHERE draftBookId = :draftBookId")
    suspend fun deleteStoryNotesForBook(draftBookId: Long)

    // --- Chapter Snapshots ---
    @Query("SELECT * FROM chapter_snapshots WHERE chapterId = :chapterId ORDER BY createdAt DESC, id DESC")
    fun observeSnapshots(chapterId: Long): Flow<List<ChapterSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: ChapterSnapshotEntity): Long

    @Delete
    suspend fun deleteSnapshot(snapshot: ChapterSnapshotEntity)

    @Query("DELETE FROM chapter_snapshots WHERE chapterId = :chapterId")
    suspend fun deleteSnapshotsForChapter(chapterId: Long)

    @Query("DELETE FROM chapter_snapshots WHERE chapterId IN (SELECT id FROM draft_chapters WHERE draftBookId = :draftBookId)")
    suspend fun deleteSnapshotsForBook(draftBookId: Long)

    // --- Writing Sessions (Günlük Yazma Hedefi) ---
    @Query("SELECT * FROM writing_sessions ORDER BY dateIso DESC")
    fun observeAllWritingSessions(): Flow<List<WritingSessionEntity>>

    @Query("SELECT * FROM writing_sessions WHERE draftBookId = :draftBookId AND dateIso = :dateIso LIMIT 1")
    suspend fun getWritingSession(draftBookId: Long, dateIso: String): WritingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWritingSession(session: WritingSessionEntity): Long

    @Query(
        """
        UPDATE writing_sessions
        SET wordsWritten = wordsWritten + :deltaWords, updatedAt = :updatedAt
        WHERE draftBookId = :draftBookId AND dateIso = :dateIso
        """,
    )
    suspend fun addWordsWritten(draftBookId: Long, dateIso: String, deltaWords: Int, updatedAt: Long)

    @Query("DELETE FROM writing_sessions WHERE draftBookId = :draftBookId")
    suspend fun deleteWritingSessionsForBook(draftBookId: Long)

    // --- Backup read-all queries ---
    @Query("SELECT * FROM draft_books ORDER BY id ASC")
    suspend fun getAllDraftBooksOnce(): List<DraftBookEntity>

    @Query("SELECT * FROM draft_chapters ORDER BY draftBookId ASC, orderIndex ASC, id ASC")
    suspend fun getAllChaptersOnce(): List<DraftChapterEntity>

    @Query("SELECT * FROM story_notes ORDER BY draftBookId ASC, id ASC")
    suspend fun getAllStoryNotesOnce(): List<StoryNoteEntity>

    @Query("SELECT * FROM chapter_snapshots ORDER BY chapterId ASC, createdAt ASC, id ASC")
    suspend fun getAllSnapshotsOnce(): List<ChapterSnapshotEntity>

    @Query("SELECT * FROM writing_sessions ORDER BY draftBookId ASC, dateIso ASC")
    suspend fun getAllWritingSessionsOnce(): List<WritingSessionEntity>
}
