package com.tekindev.telkit.domain.backup

import android.content.Context
import androidx.room.withTransaction
import com.tekindev.telkit.data.local.AnnotationEntity
import com.tekindev.telkit.data.local.BookmarkEntity
import com.tekindev.telkit.data.local.ChapterSnapshotEntity
import com.tekindev.telkit.data.local.DraftBookEntity
import com.tekindev.telkit.data.local.DraftChapterEntity
import com.tekindev.telkit.data.local.ReadingSessionEntity
import com.tekindev.telkit.data.local.StoryNoteEntity
import com.tekindev.telkit.data.local.TelkitDatabase
import com.tekindev.telkit.data.local.WritingSessionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupSummary(
    val createdAt: Long,
    val draftBookCount: Int,
    val chapterCount: Int,
    val storyNoteCount: Int,
    val snapshotCount: Int,
    val writingSessionCount: Int,
    val coverCount: Int,
    val readingAnnotationCount: Int,
    val readingBookmarkCount: Int,
    val readingSessionCount: Int,
)

@Serializable
data class BackupDraftBook(
    val oldId: Long,
    val title: String,
    val subtitle: String = "",
    val author: String = "",
    val genre: String = "",
    val synopsis: String = "",
    val coverColorIndex: Int = 0,
    val coverEntryName: String? = null,
    val targetWordCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupDraftChapter(
    val oldId: Long,
    val oldDraftBookId: Long,
    val orderIndex: Int,
    val title: String,
    val summary: String = "",
    val content: String = "",
    val status: String,
    val wordCount: Int = 0,
    val updatedAt: Long,
)

@Serializable
data class BackupStoryNote(
    val oldDraftBookId: Long,
    val category: String,
    val title: String,
    val summary: String = "",
    val details: String = "",
    val updatedAt: Long,
)

@Serializable
data class BackupChapterSnapshot(
    val oldChapterId: Long,
    val label: String,
    val content: String,
    val wordCount: Int,
    val createdAt: Long,
)

@Serializable
data class BackupWritingSession(
    val oldDraftBookId: Long,
    val dateIso: String,
    val wordsWritten: Int,
    val updatedAt: Long,
)

@Serializable
data class BackupReadingAnnotation(
    val bookTitle: String,
    val chapterIndex: Int,
    val blockIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val selectedText: String,
    val noteText: String,
    val highlightColor: String,
    val createdAt: Long,
)

@Serializable
data class BackupReadingBookmark(
    val bookTitle: String,
    val chapterIndex: Int,
    val blockIndex: Int,
    val label: String,
    val createdAt: Long,
)

@Serializable
data class BackupReadingSession(
    val bookTitle: String,
    val dateIso: String,
    val durationSeconds: Long,
    val updatedAt: Long,
)

@Serializable
data class TelkitBackupPayload(
    val version: Int = BACKUP_SCHEMA_VERSION,
    val createdAt: Long,
    val draftBooks: List<BackupDraftBook> = emptyList(),
    val draftChapters: List<BackupDraftChapter> = emptyList(),
    val storyNotes: List<BackupStoryNote> = emptyList(),
    val chapterSnapshots: List<BackupChapterSnapshot> = emptyList(),
    val writingSessions: List<BackupWritingSession> = emptyList(),
    val readingAnnotations: List<BackupReadingAnnotation> = emptyList(),
    val readingBookmarks: List<BackupReadingBookmark> = emptyList(),
    val readingSessions: List<BackupReadingSession> = emptyList(),
) {
    companion object {
        const val BACKUP_SCHEMA_VERSION = 1
    }
}

object TelkitBackupManager {
    const val MANIFEST_ENTRY = "manifest.json"
    const val COVERS_PREFIX = "covers/"
    private const val MAX_MANIFEST_BYTES = 20 * 1024 * 1024 // 20 MB
    private const val MAX_COVER_BYTES = 15 * 1024 * 1024 // 15 MB

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    fun suggestedFileName(date: LocalDate = LocalDate.now()): String =
        "telkit-yedek-$date.telkitbackup.zip"

    fun serializePayload(payload: TelkitBackupPayload): String =
        json.encodeToString(payload)

    fun deserializePayload(rawJson: String): TelkitBackupPayload =
        json.decodeFromString(rawJson)

    fun buildSummary(payload: TelkitBackupPayload): BackupSummary =
        BackupSummary(
            createdAt = payload.createdAt,
            draftBookCount = payload.draftBooks.size,
            chapterCount = payload.draftChapters.size,
            storyNoteCount = payload.storyNotes.size,
            snapshotCount = payload.chapterSnapshots.size,
            writingSessionCount = payload.writingSessions.size,
            coverCount = payload.draftBooks.count { !it.coverEntryName.isNullOrBlank() },
            readingAnnotationCount = payload.readingAnnotations.size,
            readingBookmarkCount = payload.readingBookmarks.size,
            readingSessionCount = payload.readingSessions.size,
        )

    fun writeBackupZip(
        payload: TelkitBackupPayload,
        coverBytesByName: Map<String, ByteArray>,
        outputStream: OutputStream,
    ) {
        ZipOutputStream(outputStream).use { zip ->
            val manifestBytes = serializePayload(payload).toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY))
            zip.write(manifestBytes)
            zip.closeEntry()

            coverBytesByName.forEach { (rawName, bytes) ->
                if (bytes.isEmpty()) return@forEach
                val safeName = rawName.substringAfterLast('/').substringAfterLast('\\')
                if (safeName.isBlank()) return@forEach
                val entryName = if (rawName.startsWith(COVERS_PREFIX)) {
                    "$COVERS_PREFIX$safeName"
                } else {
                    "$COVERS_PREFIX$safeName"
                }
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
    }

    fun readBackupZip(inputStream: InputStream): Pair<TelkitBackupPayload, Map<String, ByteArray>> {
        var manifestJson: String? = null
        val covers = mutableMapOf<String, ByteArray>()

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name
                if (!entry.isDirectory && !entryName.contains("..")) {
                    when {
                        entryName == MANIFEST_ENTRY -> {
                            val bytes = readLimited(zip, MAX_MANIFEST_BYTES)
                                ?: throw IllegalStateException("Yedek manifest dosyası çok büyük.")
                            manifestJson = bytes.toString(Charsets.UTF_8)
                        }
                        entryName.startsWith(COVERS_PREFIX) -> {
                            val bytes = readLimited(zip, MAX_COVER_BYTES)
                            if (bytes != null && bytes.isNotEmpty()) {
                                val fileName = entryName.removePrefix(COVERS_PREFIX)
                                    .substringAfterLast('/')
                                    .substringAfterLast('\\')
                                if (fileName.isNotBlank()) {
                                    covers["$COVERS_PREFIX$fileName"] = bytes
                                }
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val raw = manifestJson
            ?: throw IllegalArgumentException("Geçerli bir Telkit yedek dosyası değil (manifest.json bulunamadı).")
        val payload = runCatching { deserializePayload(raw) }
            .getOrElse { err ->
                throw IllegalArgumentException("Yedek dosyası okunamadı: ${err.localizedMessage}", err)
            }
        return payload to covers
    }

    suspend fun exportToStream(
        context: Context,
        outputStream: OutputStream,
    ): BackupSummary = withContext(Dispatchers.IO) {
        val (payload, covers) = collectBackupData(context)
        writeBackupZip(payload, covers, outputStream)
        buildSummary(payload)
    }

    suspend fun prepareShareableBackupFile(context: Context): File = withContext(Dispatchers.IO) {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, suggestedFileName())
        val (payload, covers) = collectBackupData(context)
        FileOutputStream(file).use { out ->
            writeBackupZip(payload, covers, out)
        }
        file
    }

    suspend fun inspectStream(inputStream: InputStream): BackupSummary = withContext(Dispatchers.IO) {
        val (payload, _) = readBackupZip(inputStream)
        buildSummary(payload)
    }

    suspend fun restoreFromStream(
        context: Context,
        inputStream: InputStream,
    ): BackupSummary = withContext(Dispatchers.IO) {
        val (payload, covers) = readBackupZip(inputStream)
        val database = TelkitDatabase.getInstance(context)
        val draftDao = database.draftDao()
        val bookDao = database.bookDao()
        val annotationDao = database.annotationDao()
        val bookmarkDao = database.bookmarkDao()
        val readingSessionDao = database.readingSessionDao()

        val coversDir = File(context.filesDir, "draft_covers").apply { mkdirs() }
        val writtenCoverFiles = mutableListOf<File>()

        var restoredDrafts = 0
        var restoredChapters = 0
        var restoredNotes = 0
        var restoredSnapshots = 0
        var restoredWritingSessions = 0
        var restoredCovers = 0
        var restoredAnnotations = 0
        var restoredBookmarks = 0
        var restoredReadingSessions = 0

        try {
            database.withTransaction {
                val bookIdMap = mutableMapOf<Long, Long>()
                val chapterIdMap = mutableMapOf<Long, Long>()

                for (draft in payload.draftBooks) {
                    var restoredCoverPath: String? = null
                    val entryKey = draft.coverEntryName
                    if (!entryKey.isNullOrBlank()) {
                        val coverBytes = covers[entryKey]
                        if (coverBytes != null && coverBytes.isNotEmpty()) {
                            val ext = entryKey.substringAfterLast('.', "png")
                                .lowercase()
                                .takeIf { it == "png" || it == "jpg" || it == "jpeg" }
                                ?: "png"
                            val outFile = File(coversDir, "restored_${UUID.randomUUID()}.$ext")
                            outFile.writeBytes(coverBytes)
                            writtenCoverFiles.add(outFile)
                            restoredCoverPath = outFile.absolutePath
                            restoredCovers++
                        }
                    }

                    val newBookId = draftDao.insertDraftBook(
                        DraftBookEntity(
                            id = 0L,
                            title = draft.title,
                            subtitle = draft.subtitle,
                            author = draft.author,
                            genre = draft.genre,
                            synopsis = draft.synopsis,
                            coverColorIndex = draft.coverColorIndex.coerceIn(0, 5),
                            coverPath = restoredCoverPath,
                            targetWordCount = draft.targetWordCount.coerceAtLeast(0),
                            createdAt = draft.createdAt,
                            updatedAt = draft.updatedAt,
                        ),
                    )
                    bookIdMap[draft.oldId] = newBookId
                    restoredDrafts++
                }

                for (chapter in payload.draftChapters) {
                    val newBookId = bookIdMap[chapter.oldDraftBookId] ?: continue
                    val newChapterId = draftDao.insertChapter(
                        DraftChapterEntity(
                            id = 0L,
                            draftBookId = newBookId,
                            orderIndex = chapter.orderIndex,
                            title = chapter.title,
                            summary = chapter.summary,
                            content = chapter.content,
                            status = chapter.status,
                            wordCount = chapter.wordCount,
                            updatedAt = chapter.updatedAt,
                        ),
                    )
                    chapterIdMap[chapter.oldId] = newChapterId
                    restoredChapters++
                }

                for (note in payload.storyNotes) {
                    val newBookId = bookIdMap[note.oldDraftBookId] ?: continue
                    draftDao.insertStoryNote(
                        StoryNoteEntity(
                            id = 0L,
                            draftBookId = newBookId,
                            category = note.category,
                            title = note.title,
                            summary = note.summary,
                            details = note.details,
                            updatedAt = note.updatedAt,
                        ),
                    )
                    restoredNotes++
                }

                for (snap in payload.chapterSnapshots) {
                    val newChapterId = chapterIdMap[snap.oldChapterId] ?: continue
                    draftDao.insertSnapshot(
                        ChapterSnapshotEntity(
                            id = 0L,
                            chapterId = newChapterId,
                            label = snap.label,
                            content = snap.content,
                            wordCount = snap.wordCount,
                            createdAt = snap.createdAt,
                        ),
                    )
                    restoredSnapshots++
                }

                for (session in payload.writingSessions) {
                    val newBookId = bookIdMap[session.oldDraftBookId] ?: continue
                    runCatching {
                        draftDao.insertWritingSession(
                            WritingSessionEntity(
                                id = 0L,
                                draftBookId = newBookId,
                                dateIso = session.dateIso,
                                wordsWritten = session.wordsWritten,
                                updatedAt = session.updatedAt,
                            ),
                        )
                        restoredWritingSessions++
                    }
                }

                // Non-destructively restore reading bookmarks, annotations, and sessions matched by book title
                val booksByTitle = bookDao.getAllBooksOnce().groupBy { normalizeTitle(it.title) }

                for (bm in payload.readingBookmarks) {
                    val targetBook = booksByTitle[normalizeTitle(bm.bookTitle)]?.firstOrNull() ?: continue
                    val existing = bookmarkDao.getBookmarksOnce(targetBook.id)
                    val alreadyPresent = existing.any {
                        it.chapterIndex == bm.chapterIndex && it.blockIndex == bm.blockIndex
                    }
                    if (!alreadyPresent) {
                        bookmarkDao.insertBookmark(
                            BookmarkEntity(
                                id = 0L,
                                bookId = targetBook.id,
                                chapterIndex = bm.chapterIndex,
                                blockIndex = bm.blockIndex,
                                label = bm.label,
                                createdAt = bm.createdAt,
                            ),
                        )
                        restoredBookmarks++
                    }
                }

                for (ann in payload.readingAnnotations) {
                    val targetBook = booksByTitle[normalizeTitle(ann.bookTitle)]?.firstOrNull() ?: continue
                    val existing = annotationDao.getAnnotationsOnce(targetBook.id)
                    val alreadyPresent = existing.any {
                        it.chapterIndex == ann.chapterIndex &&
                            it.blockIndex == ann.blockIndex &&
                            it.selectedText == ann.selectedText &&
                            it.noteText == ann.noteText
                    }
                    if (!alreadyPresent) {
                        annotationDao.insertAnnotation(
                            AnnotationEntity(
                                id = 0L,
                                bookId = targetBook.id,
                                chapterIndex = ann.chapterIndex,
                                blockIndex = ann.blockIndex,
                                startOffset = ann.startOffset,
                                endOffset = ann.endOffset,
                                selectedText = ann.selectedText,
                                noteText = ann.noteText,
                                highlightColor = ann.highlightColor,
                                createdAt = ann.createdAt,
                            ),
                        )
                        restoredAnnotations++
                    }
                }

                for (rs in payload.readingSessions) {
                    val targetBook = booksByTitle[normalizeTitle(rs.bookTitle)]?.firstOrNull() ?: continue
                    val existing = readingSessionDao.getSession(targetBook.id, rs.dateIso)
                    if (existing == null) {
                        readingSessionDao.insertSession(
                            ReadingSessionEntity(
                                id = 0L,
                                bookId = targetBook.id,
                                dateIso = rs.dateIso,
                                durationSeconds = rs.durationSeconds,
                                updatedAt = rs.updatedAt,
                            ),
                        )
                        restoredReadingSessions++
                    } else if (rs.durationSeconds > existing.durationSeconds) {
                        val delta = rs.durationSeconds - existing.durationSeconds
                        readingSessionDao.addDuration(
                            bookId = targetBook.id,
                            dateIso = rs.dateIso,
                            deltaSeconds = delta,
                            updatedAt = maxOf(existing.updatedAt, rs.updatedAt),
                        )
                        restoredReadingSessions++
                    }
                }
            }
        } catch (err: Exception) {
            writtenCoverFiles.forEach { file -> runCatching { file.delete() } }
            throw err
        }

        BackupSummary(
            createdAt = payload.createdAt,
            draftBookCount = restoredDrafts,
            chapterCount = restoredChapters,
            storyNoteCount = restoredNotes,
            snapshotCount = restoredSnapshots,
            writingSessionCount = restoredWritingSessions,
            coverCount = restoredCovers,
            readingAnnotationCount = restoredAnnotations,
            readingBookmarkCount = restoredBookmarks,
            readingSessionCount = restoredReadingSessions,
        )
    }

    private suspend fun collectBackupData(
        context: Context,
    ): Pair<TelkitBackupPayload, Map<String, ByteArray>> {
        val database = TelkitDatabase.getInstance(context)
        val draftDao = database.draftDao()
        val bookDao = database.bookDao()
        val annotationDao = database.annotationDao()
        val bookmarkDao = database.bookmarkDao()
        val readingSessionDao = database.readingSessionDao()

        val draftBooks = draftDao.getAllDraftBooksOnce()
        val draftChapters = draftDao.getAllChaptersOnce()
        val storyNotes = draftDao.getAllStoryNotesOnce()
        val snapshots = draftDao.getAllSnapshotsOnce()
        val writingSessions = draftDao.getAllWritingSessionsOnce()

        val booksById = bookDao.getAllBooksOnce().associateBy { it.id }
        val annotations = annotationDao.getAllAnnotationsOnce()
        val bookmarks = bookmarkDao.getAllBookmarksOnce()
        val readingSessions = readingSessionDao.getAllSessionsOnce()

        val coverBytesByName = mutableMapOf<String, ByteArray>()
        val backupDraftBooks = draftBooks.map { book ->
            var coverEntryName: String? = null
            val path = book.coverPath
            if (!path.isNullOrBlank()) {
                val file = File(path)
                if (file.exists() && file.isFile) {
                    val bytes = runCatching { file.readBytes() }.getOrNull()
                    if (bytes != null && bytes.isNotEmpty()) {
                        val ext = file.extension.lowercase()
                            .takeIf { it == "png" || it == "jpg" || it == "jpeg" }
                            ?: "png"
                        val entry = "${COVERS_PREFIX}draft_${book.id}.$ext"
                        coverBytesByName[entry] = bytes
                        coverEntryName = entry
                    }
                }
            }
            BackupDraftBook(
                oldId = book.id,
                title = book.title,
                subtitle = book.subtitle,
                author = book.author,
                genre = book.genre,
                synopsis = book.synopsis,
                coverColorIndex = book.coverColorIndex,
                coverEntryName = coverEntryName,
                targetWordCount = book.targetWordCount,
                createdAt = book.createdAt,
                updatedAt = book.updatedAt,
            )
        }

        val payload = TelkitBackupPayload(
            createdAt = System.currentTimeMillis(),
            draftBooks = backupDraftBooks,
            draftChapters = draftChapters.map { ch ->
                BackupDraftChapter(
                    oldId = ch.id,
                    oldDraftBookId = ch.draftBookId,
                    orderIndex = ch.orderIndex,
                    title = ch.title,
                    summary = ch.summary,
                    content = ch.content,
                    status = ch.status,
                    wordCount = ch.wordCount,
                    updatedAt = ch.updatedAt,
                )
            },
            storyNotes = storyNotes.map { note ->
                BackupStoryNote(
                    oldDraftBookId = note.draftBookId,
                    category = note.category,
                    title = note.title,
                    summary = note.summary,
                    details = note.details,
                    updatedAt = note.updatedAt,
                )
            },
            chapterSnapshots = snapshots.map { snap ->
                BackupChapterSnapshot(
                    oldChapterId = snap.chapterId,
                    label = snap.label,
                    content = snap.content,
                    wordCount = snap.wordCount,
                    createdAt = snap.createdAt,
                )
            },
            writingSessions = writingSessions.map { ws ->
                BackupWritingSession(
                    oldDraftBookId = ws.draftBookId,
                    dateIso = ws.dateIso,
                    wordsWritten = ws.wordsWritten,
                    updatedAt = ws.updatedAt,
                )
            },
            readingAnnotations = annotations.mapNotNull { ann ->
                val title = booksById[ann.bookId]?.title ?: return@mapNotNull null
                BackupReadingAnnotation(
                    bookTitle = title,
                    chapterIndex = ann.chapterIndex,
                    blockIndex = ann.blockIndex,
                    startOffset = ann.startOffset,
                    endOffset = ann.endOffset,
                    selectedText = ann.selectedText,
                    noteText = ann.noteText,
                    highlightColor = ann.highlightColor,
                    createdAt = ann.createdAt,
                )
            },
            readingBookmarks = bookmarks.mapNotNull { bm ->
                val title = booksById[bm.bookId]?.title ?: return@mapNotNull null
                BackupReadingBookmark(
                    bookTitle = title,
                    chapterIndex = bm.chapterIndex,
                    blockIndex = bm.blockIndex,
                    label = bm.label,
                    createdAt = bm.createdAt,
                )
            },
            readingSessions = readingSessions.mapNotNull { rs ->
                val title = booksById[rs.bookId]?.title ?: return@mapNotNull null
                BackupReadingSession(
                    bookTitle = title,
                    dateIso = rs.dateIso,
                    durationSeconds = rs.durationSeconds,
                    updatedAt = rs.updatedAt,
                )
            },
        )

        return payload to coverBytesByName
    }

    private fun readLimited(input: InputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun normalizeTitle(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").lowercase()
}
