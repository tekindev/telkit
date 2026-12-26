package com.tekindev.telkit.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.tekindev.telkit.data.cache.ParsedBookCache
import com.tekindev.telkit.data.local.AnnotationEntity
import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.data.local.BookmarkEntity
import com.tekindev.telkit.data.local.ReadingSessionEntity
import com.tekindev.telkit.data.local.TelkitDatabase
import com.tekindev.telkit.data.logging.AppErrorLogger
import com.tekindev.telkit.data.parser.BookParserFactory
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.HighlightColor
import com.tekindev.telkit.domain.model.ParsedBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipFile
import kotlin.math.abs

class BookRepository(private val context: Context) {
    private val database = TelkitDatabase.getInstance(context)
    private val bookDao = database.bookDao()
    private val bookmarkDao = database.bookmarkDao()
    private val annotationDao = database.annotationDao()
    private val readingSessionDao = database.readingSessionDao()

    fun observeBooks(): Flow<List<BookEntity>> = bookDao.observeAllBooks()

    fun observeReadingSessions(): Flow<List<ReadingSessionEntity>> =
        readingSessionDao.observeAllSessions()

    suspend fun recordReadingTime(
        bookId: Long,
        deltaSeconds: Long,
        dateIso: String = LocalDate.now().toString(),
    ) = withContext(Dispatchers.IO) {
        if (deltaSeconds <= 0L) return@withContext
        val now = System.currentTimeMillis()
        val existing = readingSessionDao.getSession(bookId, dateIso)
        if (existing == null) {
            runCatching {
                readingSessionDao.insertSession(
                    ReadingSessionEntity(
                        bookId = bookId,
                        dateIso = dateIso,
                        durationSeconds = deltaSeconds,
                        updatedAt = now,
                    ),
                )
            }.onFailure {
                readingSessionDao.addDuration(bookId, dateIso, deltaSeconds, now)
            }
        } else {
            readingSessionDao.addDuration(bookId, dateIso, deltaSeconds, now)
        }
    }

    fun observeBookmarks(bookId: Long): Flow<List<BookmarkEntity>> =
        bookmarkDao.observeBookmarks(bookId)

    fun observeAnnotations(bookId: Long): Flow<List<AnnotationEntity>> =
        annotationDao.observeAnnotations(bookId)

    suspend fun toggleBookmark(
        bookId: Long,
        chapterIndex: Int,
        blockIndex: Int,
        label: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = bookmarkDao.getBookmarksOnce(bookId).firstOrNull {
            it.chapterIndex == chapterIndex && it.blockIndex == blockIndex
        }
        if (existing != null) {
            bookmarkDao.deleteBookmark(existing)
            false
        } else {
            bookmarkDao.insertBookmark(
                BookmarkEntity(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    blockIndex = blockIndex,
                    label = label.trim().ifBlank { "Bölüm ${chapterIndex + 1}" },
                    createdAt = System.currentTimeMillis(),
                ),
            )
            true
        }
    }

    suspend fun deleteBookmark(bookmark: BookmarkEntity) = withContext(Dispatchers.IO) {
        bookmarkDao.deleteBookmark(bookmark)
    }

    suspend fun upsertBlockAnnotation(
        bookId: Long,
        chapterIndex: Int,
        blockIndex: Int,
        blockText: String,
        noteText: String,
        color: HighlightColor,
        existingId: Long? = null,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (existingId != null && existingId > 0L) {
            annotationDao.updateAnnotation(
                AnnotationEntity(
                    id = existingId,
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    blockIndex = blockIndex,
                    startOffset = 0,
                    endOffset = blockText.length,
                    selectedText = blockText,
                    noteText = noteText.trim(),
                    highlightColor = color.name,
                    createdAt = now,
                ),
            )
        } else {
            annotationDao.insertAnnotation(
                AnnotationEntity(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    blockIndex = blockIndex,
                    startOffset = 0,
                    endOffset = blockText.length,
                    selectedText = blockText,
                    noteText = noteText.trim(),
                    highlightColor = color.name,
                    createdAt = now,
                ),
            )
        }
    }

    suspend fun deleteAnnotation(annotation: AnnotationEntity) = withContext(Dispatchers.IO) {
        annotationDao.deleteAnnotation(annotation)
    }

    suspend fun getBookById(id: Long): BookEntity? = withContext(Dispatchers.IO) {
        bookDao.getBookById(id)
    }

    suspend fun importBook(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "Kitap"
            val booksDir = File(context.filesDir, "books").apply { mkdirs() }
            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            val tempFile = File(booksDir, "${UUID.randomUUID()}.tmp")

            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: runCatching {
                        context.contentResolver.openFileDescriptor(uri, "r")?.let { pfd ->
                            ParcelFileDescriptor.AutoCloseInputStream(pfd)
                        }
                    }.getOrNull()
                    ?: throw IllegalStateException("Dosya okunamadı.")
                inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (tempFile.length() == 0L) {
                    throw IllegalArgumentException("Seçilen dosya boş görünüyor.")
                }

                val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                importFromTempFile(tempFile, displayName, mimeType, booksDir, coversDir)
            } finally {
                if (tempFile.exists()) tempFile.delete()
            }
        }
    }

    suspend fun importLocalFile(sourceFile: File, displayName: String): Result<BookEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!sourceFile.exists() || sourceFile.length() == 0L) {
                    throw IllegalArgumentException("Oluşturulan kitap dosyası boş görünüyor.")
                }
                val booksDir = File(context.filesDir, "books").apply { mkdirs() }
                val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
                val tempFile = File(booksDir, "${UUID.randomUUID()}.tmp")
                try {
                    sourceFile.copyTo(tempFile, overwrite = true)
                    importFromTempFile(tempFile, displayName, mimeType = null, booksDir = booksDir, coversDir = coversDir)
                } finally {
                    if (tempFile.exists()) tempFile.delete()
                }
            }
        }

    private suspend fun importFromTempFile(
        tempFile: File,
        displayName: String,
        mimeType: String?,
        booksDir: File,
        coversDir: File,
    ): BookEntity {
        val format = BookFormat.fromFileName(displayName)
            ?: BookFormat.fromMimeType(mimeType)
            ?: detectFormatFromFile(tempFile)
            ?: run {
                AppErrorLogger.warn(
                    tag = "IMPORT",
                    message = "Desteklenmeyen dosya türü (mime=${mimeType ?: "yok"}, boyut=${tempFile.length()} B)",
                )
                throw IllegalArgumentException(
                    "Desteklenmeyen dosya türü: $displayName. Lütfen EPUB, PDF, DOCX veya TXT dosyası seç.",
                )
            }

        val targetFile = File(booksDir, "${UUID.randomUUID()}.${format.extension}")
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        val fallbackTitle = displayName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Adsız Kitap" }
        val parsed = try {
            BookParserFactory.forFormat(format).parse(targetFile, fallbackTitle)
        } catch (e: Exception) {
            AppErrorLogger.error(
                tag = "PARSER",
                message = "Kitap ayrıştırma hatası (format=${format.name}, boyut=${targetFile.length()} B)",
                throwable = e,
            )
            targetFile.delete()
            throw IllegalStateException(
                "Kitap ayrıştırılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}",
                e,
            )
        }

        val coverPath = saveCoverIfAvailable(coversDir, targetFile, format, parsed.coverBytes)
        val colorIndex = abs(parsed.title.hashCode()) % COVER_PALETTE_COUNT

        val entity = BookEntity(
            title = parsed.title,
            author = parsed.author,
            format = format.name,
            filePath = targetFile.absolutePath,
            coverPath = coverPath,
            coverColorIndex = colorIndex,
            totalChapters = parsed.chapters.size.coerceAtLeast(1),
            fileSizeBytes = targetFile.length(),
            addedAt = System.currentTimeMillis(),
        )
        val id = bookDao.insertBook(entity)
        ParsedBookCache.save(context.filesDir, id, parsed)
        return entity.copy(id = id)
    }

    private fun detectFormatFromFile(file: File): BookFormat? {
        if (!file.exists() || file.length() == 0L) return null
        val header = ByteArray(8)
        val read = runCatching { file.inputStream().use { it.read(header) } }.getOrDefault(0)
        if (read >= 4 &&
            header[0] == '%'.code.toByte() &&
            header[1] == 'P'.code.toByte() &&
            header[2] == 'D'.code.toByte() &&
            header[3] == 'F'.code.toByte()
        ) {
            return BookFormat.PDF
        }
        if (read >= 4 &&
            header[0] == 'P'.code.toByte() &&
            header[1] == 'K'.code.toByte() &&
            header[2] == 0x03.toByte() &&
            header[3] == 0x04.toByte()
        ) {
            return runCatching {
                ZipFile(file).use { zip ->
                    when {
                        zip.getEntry("META-INF/container.xml") != null -> BookFormat.EPUB
                        zip.getEntry("word/document.xml") != null -> BookFormat.DOCX
                        else -> null
                    }
                }
            }.getOrNull()
        }
        // Check if file looks like plain text (no NUL bytes in first 2 KB)
        val sampleSize = minOf(file.length(), 2048L).toInt()
        val sample = ByteArray(sampleSize)
        val sampleRead = runCatching { file.inputStream().use { it.read(sample) } }.getOrDefault(0)
        if (sampleRead > 0 && sample.take(sampleRead).none { it == 0.toByte() }) {
            return BookFormat.TXT
        }
        return null
    }

    suspend fun loadParsedBook(book: BookEntity): Result<ParsedBook> = withContext(Dispatchers.IO) {
        runCatching {
            ParsedBookCache.load(context.filesDir, book.id)?.let { return@runCatching it }
            val file = File(book.filePath)
            if (!file.exists()) {
                AppErrorLogger.error(
                    tag = "PARSER",
                    message = "Kitap dosyası bulunamadı (id=${book.id}, format=${book.format})",
                )
                throw IllegalStateException("Kitap dosyası cihazda bulunamadı.")
            }
            val format = BookFormat.fromStorageName(book.format)
            val parsed = BookParserFactory.forFormat(format).parse(file, book.title)
            ParsedBookCache.save(context.filesDir, book.id, parsed)
            parsed
        }.onFailure { err ->
            AppErrorLogger.error(
                tag = "PARSER",
                message = "Kitap yükleme hatası (id=${book.id}, format=${book.format})",
                throwable = err,
            )
        }
    }

    suspend fun updateProgress(
        bookId: Long,
        chapterIndex: Int,
        blockIndex: Int,
        totalChapters: Int,
    ) = withContext(Dispatchers.IO) {
        val safeTotal = totalChapters.coerceAtLeast(1)
        val safeChapter = chapterIndex.coerceIn(0, safeTotal - 1)
        val percent = (((safeChapter + 1).toFloat() / safeTotal.toFloat()) * 100f)
            .toInt()
            .coerceIn(0, 100)
        bookDao.updateProgress(
            bookId = bookId,
            chapterIndex = safeChapter,
            blockIndex = blockIndex,
            progressPercent = percent,
            lastOpenedAt = System.currentTimeMillis(),
        )
    }

    suspend fun updateCover(
        bookId: Long,
        customTitle: String,
        coverColorIndex: Int,
    ) = withContext(Dispatchers.IO) {
        val existing = bookDao.getBookById(bookId) ?: return@withContext
        bookDao.updateBookMetadata(
            bookId = bookId,
            customTitle = customTitle.trim().ifBlank { existing.title },
            customAuthor = existing.author,
            coverColorIndex = coverColorIndex.coerceIn(0, COVER_PALETTE_COUNT - 1),
            coverPath = existing.coverPath,
        )
    }

    suspend fun updateBookDetails(
        book: BookEntity,
        customTitle: String,
        customAuthor: String,
        coverColorIndex: Int,
        newCoverUri: Uri?,
        removeCustomCover: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            var resolvedCoverPath = book.coverPath

            if (newCoverUri != null) {
                val savedPath = saveCustomCoverImage(coversDir, newCoverUri)
                    ?: throw IllegalStateException("Seçilen görsel okunamadı.")
                if (!book.coverPath.isNullOrBlank() && book.coverPath != savedPath) {
                    runCatching { File(book.coverPath).delete() }
                }
                resolvedCoverPath = savedPath
            } else if (removeCustomCover) {
                book.coverPath?.let { path -> runCatching { File(path).delete() } }
                resolvedCoverPath = null
            }

            bookDao.updateBookMetadata(
                bookId = book.id,
                customTitle = customTitle.trim().ifBlank { book.title },
                customAuthor = customAuthor.trim().ifBlank { "Bilinmeyen Yazar" },
                coverColorIndex = coverColorIndex.coerceIn(0, COVER_PALETTE_COUNT - 1),
                coverPath = resolvedCoverPath,
            )
        }
    }

    suspend fun toggleFavorite(bookId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        bookDao.updateFavorite(bookId, isFavorite)
    }

    suspend fun setShelf(bookId: Long, shelf: String) = withContext(Dispatchers.IO) {
        bookDao.updateShelf(bookId, shelf)
    }

    private fun saveCustomCoverImage(coversDir: File, uri: Uri): String? = runCatching {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: return null
        val maxSide = 600
        val scale = minOf(
            maxSide.toFloat() / decoded.width.coerceAtLeast(1),
            maxSide.toFloat() / decoded.height.coerceAtLeast(1),
            1f,
        )
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * scale).toInt().coerceAtLeast(1),
                (decoded.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }
        val outFile = File(coversDir, "custom_${UUID.randomUUID()}.png")
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        outFile.absolutePath
    }.getOrNull()

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        bookDao.deleteBook(book)
        ParsedBookCache.delete(context.filesDir, book.id)
        runCatching { File(book.filePath).delete() }
        book.coverPath?.let { path -> runCatching { File(path).delete() } }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun saveCoverIfAvailable(
        coversDir: File,
        bookFile: File,
        format: BookFormat,
        epubCoverBytes: ByteArray?,
    ): String? {
        if (epubCoverBytes != null && epubCoverBytes.isNotEmpty()) {
            val coverFile = File(coversDir, "${UUID.randomUUID()}.img")
            return runCatching {
                coverFile.writeBytes(epubCoverBytes)
                coverFile.absolutePath
            }.getOrNull()
        }

        if (format == BookFormat.PDF) {
            return renderPdfFirstPageCover(coversDir, bookFile)
        }

        return null
    }

    private fun renderPdfFirstPageCover(coversDir: File, pdfFile: File): String? = runCatching {
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount <= 0) return null
                renderer.openPage(0).use { page ->
                    val targetWidth = 420
                    val targetHeight = (targetWidth * page.height.toFloat() / page.width.toFloat())
                        .toInt()
                        .coerceIn(480, 720)
                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    if (isMostlyBlank(bitmap)) {
                        bitmap.recycle()
                        return null
                    }

                    val outFile = File(coversDir, "${UUID.randomUUID()}.png")
                    FileOutputStream(outFile).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
                    }
                    bitmap.recycle()
                    outFile.absolutePath
                }
            }
        }
    }.getOrNull()

    private fun isMostlyBlank(bitmap: Bitmap): Boolean {
        val stepX = (bitmap.width / 12).coerceAtLeast(1)
        val stepY = (bitmap.height / 12).coerceAtLeast(1)
        var nonWhite = 0
        var total = 0
        var x = 0
        while (x < bitmap.width) {
            var y = 0
            while (y < bitmap.height) {
                val pixel = bitmap.getPixel(x, y)
                val lum = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3
                if (lum < 245) nonWhite++
                total++
                y += stepY
            }
            x += stepX
        }
        return total == 0 || (nonWhite.toFloat() / total.toFloat()) < 0.02f
    }

    companion object {
        const val COVER_PALETTE_COUNT = 6
    }
}
