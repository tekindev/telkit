package com.tekindev.telkit.domain.writing

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.tekindev.telkit.data.parser.BookParserFactory
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipFile

data class ImportedDraftChapter(
    val title: String,
    val content: String,
)

data class ImportedDraftDocument(
    val title: String,
    val author: String,
    val coverBytes: ByteArray?,
    val chapters: List<ImportedDraftChapter>,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImportedDraftDocument) return false
        return title == other.title &&
            author == other.author &&
            coverBytes.contentEquals(other.coverBytes) &&
            chapters == other.chapters
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + author.hashCode()
        result = 31 * result + (coverBytes?.contentHashCode() ?: 0)
        result = 31 * result + chapters.hashCode()
        return result
    }
}

object DraftDocumentImporter {

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
    ): ImportedDraftDocument = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(context, uri) ?: "Belge"
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val tempFile = File(context.cacheDir, "draft_import_${UUID.randomUUID()}.tmp")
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
            if (ext == "doc") {
                throw IllegalArgumentException(
                    "Eski .doc biçimi doğrudan desteklenmiyor. Dosyayı Word içinde .docx olarak kaydedip tekrar seçebilirsin.",
                )
            }
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            parseFileForDraft(tempFile, displayName, mimeType)
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    fun parseFileForDraft(
        file: File,
        displayName: String,
        mimeType: String? = null,
    ): ImportedDraftDocument {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        if (ext == "doc") {
            throw IllegalArgumentException(
                "Eski .doc biçimi doğrudan desteklenmiyor. Dosyayı Word içinde .docx olarak kaydedip tekrar seçebilirsin.",
            )
        }

        val fallbackTitle = displayName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Adsız Kitap" }

        if (ext == "md" || ext == "markdown") {
            val rawText = file.readText(Charsets.UTF_8)
            return parseMarkdownForDraft(rawText, fallbackTitle)
        }

        val format = BookFormat.fromFileName(displayName)
            ?: BookFormat.fromMimeType(mimeType)
            ?: detectFormatFromFile(file)
            ?: throw IllegalArgumentException(
                "Desteklenmeyen dosya türü: $displayName. Lütfen DOCX, PDF, TXT, MD veya EPUB dosyası seç.",
            )

        val parsed = BookParserFactory.forFormat(format).parse(file, fallbackTitle)
        val rawChapters = parsed.chapters.mapIndexed { idx, ch ->
            val chapterTitle = ch.title.trim().ifBlank { "Bölüm ${idx + 1}" }
            val markdownBody = convertBlocksToEditableMarkdown(
                blocks = ch.blocks,
                skipFirstHeadingMatching = chapterTitle,
            )
            ImportedDraftChapter(title = chapterTitle, content = markdownBody)
        }
        val nonEmpty = rawChapters.filter { it.content.isNotBlank() }
        val finalChapters = when {
            nonEmpty.isNotEmpty() -> nonEmpty
            rawChapters.isNotEmpty() -> listOf(rawChapters.first())
            else -> listOf(ImportedDraftChapter(title = "Bölüm 1", content = ""))
        }

        return ImportedDraftDocument(
            title = parsed.title.trim().ifBlank { fallbackTitle },
            author = parsed.author.trim().ifBlank { "Yazar" },
            coverBytes = parsed.coverBytes?.takeIf { it.isNotEmpty() },
            chapters = finalChapters,
        )
    }

    fun parseMarkdownForDraft(
        rawText: String,
        fallbackTitle: String,
    ): ImportedDraftDocument {
        val normalized = rawText.replace("\r\n", "\n").replace('\r', '\n').trim()
        val safeTitle = fallbackTitle.trim().ifBlank { "Adsız Kitap" }
        if (normalized.isEmpty()) {
            return ImportedDraftDocument(
                title = safeTitle,
                author = "Yazar",
                coverBytes = null,
                chapters = listOf(ImportedDraftChapter("Bölüm 1", "")),
            )
        }

        val lines = normalized.split('\n')
        var detectedTitle: String? = null
        val sections = mutableListOf<Pair<String, MutableList<String>>>()
        var currentTitle: String? = null
        var currentLines = mutableListOf<String>()
        var headingCount = 0

        for (line in lines) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("# ") && !trimmed.startsWith("## ") -> {
                    val heading = trimmed.removePrefix("# ").trim()
                    if (detectedTitle == null && sections.isEmpty() && currentLines.all { it.isBlank() }) {
                        detectedTitle = heading.ifBlank { null }
                    } else {
                        if (currentTitle != null || currentLines.any { it.isNotBlank() }) {
                            sections.add((currentTitle ?: "Bölüm ${sections.size + 1}") to currentLines)
                        }
                        currentTitle = heading.ifBlank { "Bölüm ${sections.size + 1}" }
                        currentLines = mutableListOf()
                        headingCount++
                    }
                }
                trimmed.startsWith("## ") && !trimmed.startsWith("### ") -> {
                    val heading = trimmed.removePrefix("## ").trim()
                    if (currentTitle != null || currentLines.any { it.isNotBlank() }) {
                        sections.add((currentTitle ?: "Giriş") to currentLines)
                    }
                    currentTitle = heading.ifBlank { "Bölüm ${sections.size + 1}" }
                    currentLines = mutableListOf()
                    headingCount++
                }
                else -> currentLines.add(line)
            }
        }
        if (currentTitle != null || currentLines.any { it.isNotBlank() }) {
            sections.add((currentTitle ?: "Bölüm ${sections.size + 1}") to currentLines)
        }

        val chapters = if (headingCount >= 2 || (headingCount == 1 && sections.size >= 1 && sections.any { it.second.any { l -> l.isNotBlank() } })) {
            sections
                .mapIndexed { idx, (title, bodyLines) ->
                    ImportedDraftChapter(
                        title = title.trim().ifBlank { "Bölüm ${idx + 1}" },
                        content = bodyLines.joinToString("\n").trim(),
                    )
                }
                .filter { it.content.isNotBlank() }
                .ifEmpty { listOf(ImportedDraftChapter("Bölüm 1", normalized)) }
        } else {
            listOf(ImportedDraftChapter("Bölüm 1", normalized))
        }

        return ImportedDraftDocument(
            title = detectedTitle ?: safeTitle,
            author = "Yazar",
            coverBytes = null,
            chapters = chapters,
        )
    }

    fun convertBlocksToEditableMarkdown(
        blocks: List<ContentBlock>,
        skipFirstHeadingMatching: String? = null,
    ): String {
        val targetMatch = skipFirstHeadingMatching?.let(::normalizeForComparison)
        var skippedTitleHeading = false
        val out = mutableListOf<String>()

        for (block in blocks) {
            when (block) {
                is ContentBlock.Heading -> {
                    val text = block.text.trim()
                    if (text.isEmpty()) continue
                    if (!skippedTitleHeading && targetMatch != null && normalizeForComparison(text) == targetMatch) {
                        skippedTitleHeading = true
                        continue
                    }
                    val prefix = if (block.level >= 3) "### " else "## "
                    out.add("$prefix$text")
                }
                is ContentBlock.Quote -> {
                    val text = block.text.trim()
                    if (text.isNotEmpty()) out.add("> $text")
                }
                is ContentBlock.Paragraph -> {
                    val text = block.text.trim()
                    if (text.isNotEmpty()) out.add(text)
                }
            }
        }
        return out.joinToString("\n\n")
    }

    private fun normalizeForComparison(text: String): String =
        text.trim().replace(Regex("\\s+"), " ").lowercase()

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
        val sampleSize = minOf(file.length(), 2048L).toInt()
        val sample = ByteArray(sampleSize)
        val sampleRead = runCatching { file.inputStream().use { it.read(sample) } }.getOrDefault(0)
        if (sampleRead > 0 && sample.take(sampleRead).none { it == 0.toByte() }) {
            return BookFormat.TXT
        }
        return null
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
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
}
