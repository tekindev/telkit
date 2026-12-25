package com.tekindev.telkit.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.tekindev.telkit.data.local.BookEntity
import com.tekindev.telkit.data.local.TelkitDatabase
import com.tekindev.telkit.data.parser.BookParserFactory
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ParsedBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs

class BookRepository(private val context: Context) {
    private val bookDao = TelkitDatabase.getInstance(context).bookDao()

    fun observeBooks(): Flow<List<BookEntity>> = bookDao.observeAllBooks()

    suspend fun getBookById(id: Long): BookEntity? = withContext(Dispatchers.IO) {
        bookDao.getBookById(id)
    }

    suspend fun importBook(uri: Uri): Result<BookEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "Kitap.txt"
            val format = BookFormat.fromFileName(displayName)
                ?: throw IllegalArgumentException(
                    "Desteklenmeyen dosya türü: $displayName. Lütfen EPUB, PDF, DOCX veya TXT dosyası seç.",
                )

            val booksDir = File(context.filesDir, "books").apply { mkdirs() }
            val coversDir = File(context.filesDir, "covers").apply { mkdirs() }
            val targetFile = File(booksDir, "${UUID.randomUUID()}.${format.extension}")

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Dosya okunamadı.")

            val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Adsız Kitap" }
            val parsed = try {
                BookParserFactory.forFormat(format).parse(targetFile, fallbackTitle)
            } catch (e: Exception) {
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
            entity.copy(id = id)
        }
    }

    suspend fun loadParsedBook(book: BookEntity): Result<ParsedBook> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(book.filePath)
            if (!file.exists()) {
                throw IllegalStateException("Kitap dosyası cihazda bulunamadı.")
            }
            val format = BookFormat.fromStorageName(book.format)
            BookParserFactory.forFormat(format).parse(file, book.title)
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
        bookDao.updateCoverStyle(
            bookId = bookId,
            coverColorIndex = coverColorIndex.coerceIn(0, COVER_PALETTE_COUNT - 1),
            customTitle = customTitle.trim().ifBlank { "Adsız Kitap" },
        )
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        bookDao.deleteBook(book)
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
