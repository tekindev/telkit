package com.tekindev.telkit.data.parser

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

class PdfBookParser : BookParser {
    override fun parse(file: File, fallbackTitle: String): ParsedBook {
        PDDocument.load(file).use { document ->
            val info = document.documentInformation
            val title = info?.title?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTitle
            val author = info?.author?.trim()?.takeIf { it.isNotBlank() } ?: "Bilinmeyen Yazar"
            val totalPages = document.numberOfPages

            if (totalPages <= 0) {
                return ParsedBook(
                    title = title,
                    author = author,
                    format = BookFormat.PDF,
                    chapters = listOf(
                        BookChapter(
                            index = 0,
                            title = title,
                            blocks = listOf(ContentBlock.Paragraph("PDF belgesi boş görünüyor.")),
                        ),
                    ),
                )
            }

            val pagesPerChapter = if (totalPages <= 10) 1 else 5
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
            }

            val chapters = mutableListOf<BookChapter>()
            var startPage = 1
            while (startPage <= totalPages) {
                val endPage = minOf(startPage + pagesPerChapter - 1, totalPages)
                val chapterBlocks = mutableListOf<ContentBlock>()

                for (page in startPage..endPage) {
                    stripper.startPage = page
                    stripper.endPage = page
                    val rawText = stripper.getText(document)
                        .replace("\r\n", "\n")
                        .replace('\r', '\n')

                    chapterBlocks.add(ContentBlock.Heading(2, "Sayfa $page"))
                    val pageParagraphs = refoldParagraphs(rawText)
                    if (pageParagraphs.isEmpty()) {
                        chapterBlocks.add(
                            ContentBlock.Paragraph(
                                "Bu sayfada çıkarılabilir metin bulunamadı (taranmış görsel olabilir).",
                            ),
                        )
                    } else {
                        pageParagraphs.forEach { chapterBlocks.add(ContentBlock.Paragraph(it)) }
                    }
                }

                val chapterTitle = if (startPage == endPage) {
                    "Sayfa $startPage"
                } else {
                    "Sayfa $startPage – $endPage"
                }
                chapters.add(
                    BookChapter(
                        index = chapters.size,
                        title = chapterTitle,
                        blocks = chapterBlocks,
                    ),
                )
                startPage = endPage + 1
            }

            return ParsedBook(
                title = title,
                author = author,
                format = BookFormat.PDF,
                chapters = chapters,
            )
        }
    }

    private fun refoldParagraphs(rawText: String): List<String> {
        val paragraphs = mutableListOf<String>()
        val buffer = StringBuilder()

        fun flush() {
            val text = buffer.toString().replace(Regex("\\s+"), " ").trim()
            if (text.isNotEmpty()) paragraphs.add(text)
            buffer.clear()
        }

        for (rawLine in rawText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flush()
            } else {
                if (buffer.isNotEmpty() && buffer.endsWith("-")) {
                    buffer.deleteCharAt(buffer.lastIndex)
                    buffer.append(line)
                } else {
                    if (buffer.isNotEmpty()) buffer.append(' ')
                    buffer.append(line)
                }
            }
        }
        flush()
        return paragraphs
    }
}
