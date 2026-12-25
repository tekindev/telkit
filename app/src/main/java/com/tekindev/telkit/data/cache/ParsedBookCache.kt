package com.tekindev.telkit.data.cache

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class CachedBlock(
    val type: String,
    val level: Int = 0,
    val text: String,
)

@Serializable
private data class CachedChapter(
    val index: Int,
    val title: String,
    val blocks: List<CachedBlock>,
)

@Serializable
private data class CachedBook(
    val title: String,
    val author: String,
    val format: String,
    val chapters: List<CachedChapter>,
)

object ParsedBookCache {
    private val json = Json { ignoreUnknownKeys = true }

    private fun cacheFile(baseDir: File, bookId: Long): File {
        val dir = File(baseDir, "parsed_cache").apply { mkdirs() }
        return File(dir, "book_$bookId.json")
    }

    fun save(baseDir: File, bookId: Long, parsed: ParsedBook) {
        if (bookId <= 0L) return
        runCatching {
            val dto = CachedBook(
                title = parsed.title,
                author = parsed.author,
                format = parsed.format.name,
                chapters = parsed.chapters.map { ch ->
                    CachedChapter(
                        index = ch.index,
                        title = ch.title,
                        blocks = ch.blocks.map { block ->
                            when (block) {
                                is ContentBlock.Heading -> CachedBlock("H", block.level, block.text)
                                is ContentBlock.Paragraph -> CachedBlock("P", 0, block.text)
                                is ContentBlock.Quote -> CachedBlock("Q", 0, block.text)
                            }
                        },
                    )
                },
            )
            val file = cacheFile(baseDir, bookId)
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(dto), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }

    fun load(baseDir: File, bookId: Long): ParsedBook? {
        if (bookId <= 0L) return null
        val file = cacheFile(baseDir, bookId)
        if (!file.exists()) return null
        return runCatching {
            val dto = json.decodeFromString<CachedBook>(file.readText(Charsets.UTF_8))
            ParsedBook(
                title = dto.title,
                author = dto.author,
                format = BookFormat.fromStorageName(dto.format),
                chapters = dto.chapters.map { ch ->
                    BookChapter(
                        index = ch.index,
                        title = ch.title,
                        blocks = ch.blocks.map { b ->
                            when (b.type) {
                                "H" -> ContentBlock.Heading(b.level.coerceIn(1, 6), b.text)
                                "Q" -> ContentBlock.Quote(b.text)
                                else -> ContentBlock.Paragraph(b.text)
                            }
                        },
                    )
                },
            )
        }.getOrNull()
    }

    fun delete(baseDir: File, bookId: Long) {
        if (bookId <= 0L) return
        runCatching { cacheFile(baseDir, bookId).delete() }
    }
}
