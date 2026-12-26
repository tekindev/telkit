package com.tekindev.telkit.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.tekindev.telkit.data.local.ChapterSnapshotEntity
import com.tekindev.telkit.data.local.ChapterStatus
import com.tekindev.telkit.data.local.DraftBookEntity
import com.tekindev.telkit.data.local.DraftBookWithStats
import com.tekindev.telkit.data.local.DraftChapterEntity
import com.tekindev.telkit.data.local.StoryNoteCategory
import com.tekindev.telkit.data.local.StoryNoteEntity
import com.tekindev.telkit.data.local.TelkitDatabase
import com.tekindev.telkit.data.local.WritingSessionEntity
import com.tekindev.telkit.domain.writing.ImportedDraftDocument
import com.tekindev.telkit.domain.writing.WritingMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs

class DraftRepository(context: Context) {
    private val appContext = context.applicationContext
    private val database = TelkitDatabase.getInstance(appContext)
    private val draftDao = database.draftDao()

    fun observeDraftBooksWithStats(): Flow<List<DraftBookWithStats>> =
        draftDao.observeAllDraftBooksWithStats()

    fun observeDraftBook(id: Long): Flow<DraftBookEntity?> =
        draftDao.observeDraftBook(id)

    fun observeChapters(draftBookId: Long): Flow<List<DraftChapterEntity>> =
        draftDao.observeChapters(draftBookId)

    fun observeChapter(chapterId: Long): Flow<DraftChapterEntity?> =
        draftDao.observeChapter(chapterId)

    fun observeStoryNotes(draftBookId: Long): Flow<List<StoryNoteEntity>> =
        draftDao.observeStoryNotes(draftBookId)

    fun observeSnapshots(chapterId: Long): Flow<List<ChapterSnapshotEntity>> =
        draftDao.observeSnapshots(chapterId)

    fun observeAllWritingSessions(): Flow<List<WritingSessionEntity>> =
        draftDao.observeAllWritingSessions()

    suspend fun getDraftBookById(id: Long): DraftBookEntity? = withContext(Dispatchers.IO) {
        draftDao.getDraftBookById(id)
    }

    suspend fun getChapterById(chapterId: Long): DraftChapterEntity? = withContext(Dispatchers.IO) {
        draftDao.getChapterById(chapterId)
    }

    suspend fun createDraftBook(
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        synopsis: String,
        coverColorIndex: Int,
        targetWordCount: Int,
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val bookId = draftDao.insertDraftBook(
                DraftBookEntity(
                    title = title.trim().ifBlank { "Adsız Kitap" },
                    subtitle = subtitle.trim(),
                    author = author.trim().ifBlank { "Yazar" },
                    genre = genre.trim(),
                    synopsis = synopsis.trim(),
                    coverColorIndex = coverColorIndex.coerceIn(0, 5),
                    targetWordCount = targetWordCount.coerceAtLeast(0),
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            draftDao.insertChapter(
                DraftChapterEntity(
                    draftBookId = bookId,
                    orderIndex = 0,
                    title = "Bölüm 1",
                    summary = "",
                    content = "",
                    status = ChapterStatus.DRAFT.storageName,
                    wordCount = 0,
                    updatedAt = now,
                ),
            )
            bookId
        }
    }

    suspend fun createDraftBookFromImport(imported: ImportedDraftDocument): Long =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val savedCoverPath = imported.coverBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
                runCatching {
                    val coversDir = File(appContext.filesDir, "draft_covers").apply { mkdirs() }
                    val isJpeg = bytes.size >= 3 &&
                        bytes[0] == 0xFF.toByte() &&
                        bytes[1] == 0xD8.toByte() &&
                        bytes[2] == 0xFF.toByte()
                    val ext = if (isJpeg) "jpg" else "png"
                    val outFile = File(coversDir, "imported_${UUID.randomUUID()}.$ext")
                    outFile.writeBytes(bytes)
                    outFile.absolutePath
                }.getOrNull()
            }

            try {
                database.withTransaction {
                    val safeTitle = imported.title.trim().ifBlank { "Adsız Kitap" }
                    val bookId = draftDao.insertDraftBook(
                        DraftBookEntity(
                            title = safeTitle,
                            subtitle = "",
                            author = imported.author.trim().ifBlank { "Yazar" },
                            genre = "",
                            synopsis = "",
                            coverColorIndex = abs(safeTitle.hashCode()) % 6,
                            coverPath = savedCoverPath,
                            targetWordCount = 0,
                            createdAt = now,
                            updatedAt = now,
                        ),
                    )
                    val chapters = imported.chapters.ifEmpty {
                        listOf(
                            com.tekindev.telkit.domain.writing.ImportedDraftChapter("Bölüm 1", ""),
                        )
                    }
                    chapters.forEachIndexed { idx, ch ->
                        val words = WritingMetrics.analyze(ch.content).words
                        val status = if (words > 0) ChapterStatus.WRITING.storageName else ChapterStatus.DRAFT.storageName
                        draftDao.insertChapter(
                            DraftChapterEntity(
                                draftBookId = bookId,
                                orderIndex = idx,
                                title = ch.title.trim().ifBlank { "Bölüm ${idx + 1}" },
                                summary = "",
                                content = ch.content,
                                status = status,
                                wordCount = words,
                                updatedAt = now,
                            ),
                        )
                    }
                    bookId
                }
            } catch (err: Exception) {
                savedCoverPath?.let { path -> runCatching { File(path).delete() } }
                throw err
            }
        }

    suspend fun appendImportedChapters(
        draftBookId: Long,
        imported: ImportedDraftDocument,
    ): Int = withContext(Dispatchers.IO) {
        if (imported.chapters.isEmpty()) return@withContext 0
        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = draftDao.getChaptersOnce(draftBookId)
            var nextOrder = (existing.maxOfOrNull { it.orderIndex } ?: -1) + 1
            var inserted = 0
            imported.chapters.forEach { ch ->
                val words = WritingMetrics.analyze(ch.content).words
                val status = if (words > 0) ChapterStatus.WRITING.storageName else ChapterStatus.DRAFT.storageName
                draftDao.insertChapter(
                    DraftChapterEntity(
                        draftBookId = draftBookId,
                        orderIndex = nextOrder++,
                        title = ch.title.trim().ifBlank { "Bölüm $nextOrder" },
                        summary = "",
                        content = ch.content,
                        status = status,
                        wordCount = words,
                        updatedAt = now,
                    ),
                )
                inserted++
            }
            draftDao.touchDraftBook(draftBookId, now)
            inserted
        }
    }

    suspend fun updateDraftBook(
        book: DraftBookEntity,
        title: String,
        subtitle: String,
        author: String,
        genre: String,
        synopsis: String,
        coverColorIndex: Int,
        targetWordCount: Int,
    ) = withContext(Dispatchers.IO) {
        draftDao.updateDraftBook(
            book.copy(
                title = title.trim().ifBlank { book.title },
                subtitle = subtitle.trim(),
                author = author.trim().ifBlank { "Yazar" },
                genre = genre.trim(),
                synopsis = synopsis.trim(),
                coverColorIndex = coverColorIndex.coerceIn(0, 5),
                targetWordCount = targetWordCount.coerceAtLeast(0),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateDraftCoverPath(
        draftBookId: Long,
        coverPath: String?,
    ) = withContext(Dispatchers.IO) {
        val existing = draftDao.getDraftBookById(draftBookId) ?: return@withContext
        val oldPath = existing.coverPath
        draftDao.updateDraftBook(
            existing.copy(
                coverPath = coverPath,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        if (!oldPath.isNullOrBlank() && oldPath != coverPath) {
            runCatching { File(oldPath).delete() }
        }
    }

    suspend fun deleteDraftBook(book: DraftBookEntity) = withContext(Dispatchers.IO) {
        database.withTransaction {
            draftDao.deleteSnapshotsForBook(book.id)
            draftDao.deleteStoryNotesForBook(book.id)
            draftDao.deleteWritingSessionsForBook(book.id)
            draftDao.deleteChaptersForBook(book.id)
            draftDao.deleteDraftBook(book)
        }
        book.coverPath?.let { path ->
            runCatching { File(path).delete() }
        }
    }

    suspend fun addChapter(
        draftBookId: Long,
        title: String,
        summary: String,
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = draftDao.getChaptersOnce(draftBookId)
            val nextOrder = (existing.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val chapterTitle = title.trim().ifBlank { "Bölüm ${nextOrder + 1}" }
            val chapterId = draftDao.insertChapter(
                DraftChapterEntity(
                    draftBookId = draftBookId,
                    orderIndex = nextOrder,
                    title = chapterTitle,
                    summary = summary.trim(),
                    content = "",
                    status = ChapterStatus.DRAFT.storageName,
                    wordCount = 0,
                    updatedAt = now,
                ),
            )
            draftDao.touchDraftBook(draftBookId, now)
            chapterId
        }
    }

    suspend fun updateChapterContent(
        chapterId: Long,
        title: String,
        content: String,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val todayIso = LocalDate.now().toString()
        val stats = WritingMetrics.analyze(content)
        database.withTransaction {
            val existing = draftDao.getChapterById(chapterId) ?: return@withTransaction
            val deltaWords = (stats.words - existing.wordCount).coerceAtLeast(0)
            val resolvedTitle = title.trim().ifBlank { existing.title }
            val resolvedStatus = if (existing.status == ChapterStatus.DRAFT.storageName && stats.words > 0) {
                ChapterStatus.WRITING.storageName
            } else {
                existing.status
            }
            draftDao.updateChapter(
                existing.copy(
                    title = resolvedTitle,
                    content = content,
                    status = resolvedStatus,
                    wordCount = stats.words,
                    updatedAt = now,
                ),
            )
            if (deltaWords > 0) {
                recordWordsWrittenLocked(existing.draftBookId, todayIso, deltaWords, now)
            }
            draftDao.touchDraftBook(existing.draftBookId, now)
        }
    }

    private suspend fun recordWordsWrittenLocked(
        draftBookId: Long,
        dateIso: String,
        deltaWords: Int,
        now: Long,
    ) {
        val current = draftDao.getWritingSession(draftBookId, dateIso)
        if (current == null) {
            runCatching {
                draftDao.insertWritingSession(
                    WritingSessionEntity(
                        draftBookId = draftBookId,
                        dateIso = dateIso,
                        wordsWritten = deltaWords,
                        updatedAt = now,
                    ),
                )
            }.onFailure {
                draftDao.addWordsWritten(draftBookId, dateIso, deltaWords, now)
            }
        } else {
            draftDao.addWordsWritten(draftBookId, dateIso, deltaWords, now)
        }
    }

    suspend fun upsertStoryNote(
        draftBookId: Long,
        existingId: Long?,
        category: StoryNoteCategory,
        title: String,
        summary: String,
        details: String,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val note = StoryNoteEntity(
            id = existingId ?: 0L,
            draftBookId = draftBookId,
            category = category.storageName,
            title = title.trim().ifBlank { "Adsız Not" },
            summary = summary.trim(),
            details = details.trim(),
            updatedAt = now,
        )
        if (existingId != null && existingId > 0L) {
            draftDao.updateStoryNote(note)
        } else {
            draftDao.insertStoryNote(note)
        }
        draftDao.touchDraftBook(draftBookId, now)
    }

    suspend fun deleteStoryNote(note: StoryNoteEntity) = withContext(Dispatchers.IO) {
        draftDao.deleteStoryNote(note)
        draftDao.touchDraftBook(note.draftBookId, System.currentTimeMillis())
    }

    suspend fun createSnapshot(
        chapterId: Long,
        label: String,
        content: String,
    ) = withContext(Dispatchers.IO) {
        val stats = WritingMetrics.analyze(content)
        draftDao.insertSnapshot(
            ChapterSnapshotEntity(
                chapterId = chapterId,
                label = label.trim().ifBlank { "Anlık görüntü" },
                content = content,
                wordCount = stats.words,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun restoreSnapshot(
        chapterId: Long,
        snapshot: ChapterSnapshotEntity,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = draftDao.getChapterById(chapterId) ?: return@withTransaction
            if (existing.content != snapshot.content) {
                draftDao.insertSnapshot(
                    ChapterSnapshotEntity(
                        chapterId = chapterId,
                        label = "Geri yükleme öncesi otomatik yedek",
                        content = existing.content,
                        wordCount = existing.wordCount,
                        createdAt = now,
                    ),
                )
            }
            draftDao.updateChapter(
                existing.copy(
                    content = snapshot.content,
                    wordCount = WritingMetrics.analyze(snapshot.content).words,
                    updatedAt = now,
                ),
            )
            draftDao.touchDraftBook(existing.draftBookId, now)
        }
    }

    suspend fun deleteSnapshot(snapshot: ChapterSnapshotEntity) = withContext(Dispatchers.IO) {
        draftDao.deleteSnapshot(snapshot)
    }

    suspend fun updateChapterMeta(
        chapterId: Long,
        title: String,
        summary: String,
        status: ChapterStatus,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val existing = draftDao.getChapterById(chapterId) ?: return@withTransaction
            draftDao.updateChapter(
                existing.copy(
                    title = title.trim().ifBlank { existing.title },
                    summary = summary.trim(),
                    status = status.storageName,
                    updatedAt = now,
                ),
            )
            draftDao.touchDraftBook(existing.draftBookId, now)
        }
    }

    suspend fun moveChapter(
        draftBookId: Long,
        chapterId: Long,
        moveUp: Boolean,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val ordered = draftDao.getChaptersOnce(draftBookId).toMutableList()
            val idx = ordered.indexOfFirst { it.id == chapterId }
            if (idx == -1) return@withTransaction
            val targetIdx = if (moveUp) idx - 1 else idx + 1
            if (targetIdx !in ordered.indices) return@withTransaction
            val item = ordered.removeAt(idx)
            ordered.add(targetIdx, item)
            val reindexed = ordered.mapIndexed { newIdx, ch ->
                ch.copy(orderIndex = newIdx)
            }
            draftDao.updateChapters(reindexed)
            draftDao.touchDraftBook(draftBookId, now)
        }
    }

    suspend fun deleteChapter(chapter: DraftChapterEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            draftDao.deleteSnapshotsForChapter(chapter.id)
            draftDao.deleteChapter(chapter)
            val remaining = draftDao.getChaptersOnce(chapter.draftBookId)
                .mapIndexed { newIdx, ch -> ch.copy(orderIndex = newIdx) }
            if (remaining.isNotEmpty()) {
                draftDao.updateChapters(remaining)
            }
            draftDao.touchDraftBook(chapter.draftBookId, now)
        }
    }
}
