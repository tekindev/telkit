package com.tekindev.telkit.domain.model

enum class BookFormat(
    val extension: String,
    val label: String,
) {
    EPUB("epub", "EPUB"),
    PDF("pdf", "PDF"),
    DOCX("docx", "DOCX"),
    TXT("txt", "TXT"),
    ;

    companion object {
        fun fromFileName(name: String): BookFormat? {
            val ext = name.substringAfterLast('.', "").lowercase()
            return when (ext) {
                "epub" -> EPUB
                "pdf" -> PDF
                "docx" -> DOCX
                "txt", "md", "markdown" -> TXT
                else -> null
            }
        }

        fun fromMimeType(mimeType: String?): BookFormat? {
            val clean = mimeType?.substringBefore(';')?.trim()?.lowercase() ?: return null
            return when (clean) {
                "application/epub+zip" -> EPUB
                "application/pdf" -> PDF
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> DOCX
                "text/plain", "text/markdown", "text/x-markdown" -> TXT
                else -> null
            }
        }

        fun fromStorageName(value: String): BookFormat =
            entries.firstOrNull { it.name == value } ?: TXT
    }
}

sealed interface ContentBlock {
    data class Heading(val level: Int, val text: String) : ContentBlock
    data class Paragraph(val text: String) : ContentBlock
    data class Quote(val text: String) : ContentBlock
}

data class BookChapter(
    val index: Int,
    val title: String,
    val blocks: List<ContentBlock>,
)

data class ParsedBook(
    val title: String,
    val author: String,
    val format: BookFormat,
    val chapters: List<BookChapter>,
    val coverBytes: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedBook) return false
        return title == other.title &&
            author == other.author &&
            format == other.format &&
            chapters == other.chapters &&
            coverBytes.contentEquals(other.coverBytes)
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + author.hashCode()
        result = 31 * result + format.hashCode()
        result = 31 * result + chapters.hashCode()
        result = 31 * result + (coverBytes?.contentHashCode() ?: 0)
        return result
    }
}
