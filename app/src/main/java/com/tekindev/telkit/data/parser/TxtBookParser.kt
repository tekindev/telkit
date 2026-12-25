package com.tekindev.telkit.data.parser

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

class TxtBookParser : BookParser {
    override fun parse(file: File, fallbackTitle: String): ParsedBook {
        val rawBytes = file.readBytes()
        val text = decodeText(rawBytes)
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .removePrefix("\uFEFF")

        val blocks = parseBlocks(text)
        val firstHeading = blocks.filterIsInstance<ContentBlock.Heading>().firstOrNull()?.text
        val title = firstHeading?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val chapters = groupIntoChapters(blocks, fallbackTitle = title)

        return ParsedBook(
            title = title,
            author = "Bilinmeyen Yazar",
            format = BookFormat.TXT,
            chapters = chapters,
        )
    }

    private fun decodeText(bytes: ByteArray): String {
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            val turkishCharset = runCatching { Charset.forName("windows-1254") }
                .getOrDefault(Charsets.ISO_8859_1)
            String(bytes, turkishCharset)
        }
    }

    private fun parseBlocks(text: String): List<ContentBlock> {
        val blocks = mutableListOf<ContentBlock>()
        val paragraphBuffer = StringBuilder()

        fun flushParagraph() {
            val content = paragraphBuffer.toString().trim()
            if (content.isNotEmpty()) {
                blocks.add(ContentBlock.Paragraph(content))
            }
            paragraphBuffer.clear()
        }

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            when {
                line.isEmpty() -> flushParagraph()
                line.startsWith("#") && HEADING_REGEX.matches(line) -> {
                    flushParagraph()
                    val match = HEADING_REGEX.matchEntire(line)!!
                    val level = match.groupValues[1].length.coerceIn(1, 4)
                    val headingText = match.groupValues[2].trim()
                    if (headingText.isNotEmpty()) {
                        blocks.add(ContentBlock.Heading(level, headingText))
                    }
                }
                line.startsWith(">") -> {
                    flushParagraph()
                    val quoteText = line.removePrefix(">").trim()
                    if (quoteText.isNotEmpty()) {
                        blocks.add(ContentBlock.Quote(quoteText))
                    }
                }
                else -> {
                    if (paragraphBuffer.isNotEmpty()) paragraphBuffer.append(' ')
                    paragraphBuffer.append(line)
                }
            }
        }
        flushParagraph()

        if (blocks.isEmpty()) {
            blocks.add(ContentBlock.Paragraph("Bu dosya boş görünüyor."))
        }
        return blocks
    }

    private fun groupIntoChapters(
        blocks: List<ContentBlock>,
        fallbackTitle: String,
    ): List<BookChapter> {
        val hasTopHeadings = blocks.count { it is ContentBlock.Heading && it.level <= 2 } >= 2
        if (hasTopHeadings) {
            val chapters = mutableListOf<BookChapter>()
            var currentTitle = fallbackTitle
            val currentBlocks = mutableListOf<ContentBlock>()

            for (block in blocks) {
                if (block is ContentBlock.Heading && block.level <= 2 && currentBlocks.isNotEmpty()) {
                    chapters.add(BookChapter(chapters.size, currentTitle, currentBlocks.toList()))
                    currentBlocks.clear()
                    currentTitle = block.text
                } else if (block is ContentBlock.Heading && block.level <= 2 && currentBlocks.isEmpty()) {
                    currentTitle = block.text
                }
                currentBlocks.add(block)
            }
            if (currentBlocks.isNotEmpty()) {
                chapters.add(BookChapter(chapters.size, currentTitle, currentBlocks.toList()))
            }
            return chapters
        }

        val chunked = blocks.chunked(BLOCKS_PER_CHAPTER)
        return chunked.mapIndexed { index, chunk ->
            val chapterTitle = if (chunked.size == 1) {
                fallbackTitle
            } else {
                "Bölüm ${index + 1}"
            }
            BookChapter(index = index, title = chapterTitle, blocks = chunk)
        }
    }

    private companion object {
        val HEADING_REGEX = Regex("^(#{1,6})\\s+(.*)$")
        const val BLOCKS_PER_CHAPTER = 60
    }
}
