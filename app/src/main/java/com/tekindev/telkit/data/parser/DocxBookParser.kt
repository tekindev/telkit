package com.tekindev.telkit.data.parser

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

class DocxBookParser : BookParser {
    override fun parse(file: File, fallbackTitle: String): ParsedBook {
        ZipFile(file).use { zip ->
            val (metaTitle, metaAuthor) = readCoreMetadata(zip)
            val documentEntry = zip.getEntry("word/document.xml")
                ?: return ParsedBook(
                    title = metaTitle ?: fallbackTitle,
                    author = metaAuthor ?: "Bilinmeyen Yazar",
                    format = BookFormat.DOCX,
                    chapters = listOf(
                        BookChapter(
                            index = 0,
                            title = metaTitle ?: fallbackTitle,
                            blocks = listOf(ContentBlock.Paragraph("DOCX belge içeriği bulunamadı.")),
                        ),
                    ),
                )

            val blocks = zip.getInputStream(documentEntry).use { extractBlocks(it) }
            val resolvedTitle = metaTitle?.takeIf { it.isNotBlank() }
                ?: blocks.filterIsInstance<ContentBlock.Heading>().firstOrNull()?.text
                ?: fallbackTitle
            val resolvedAuthor = metaAuthor?.takeIf { it.isNotBlank() } ?: "Bilinmeyen Yazar"

            val chapters = groupIntoChapters(blocks, resolvedTitle)
            return ParsedBook(
                title = resolvedTitle,
                author = resolvedAuthor,
                format = BookFormat.DOCX,
                chapters = chapters,
            )
        }
    }

    private fun readCoreMetadata(zip: ZipFile): Pair<String?, String?> {
        val coreEntry = zip.getEntry("docProps/core.xml") ?: return null to null
        return runCatching {
            val doc = zip.getInputStream(coreEntry).use { parseXml(it) }
            val title = firstTextByLocalName(doc, "title")
            val author = firstTextByLocalName(doc, "creator")
            title to author
        }.getOrDefault(null to null)
    }

    private fun extractBlocks(input: InputStream): List<ContentBlock> {
        val doc = parseXml(input)
        val body = doc.getElementsByTagName("*").let { nodes ->
            (0 until nodes.length)
                .map { nodes.item(it) }
                .filterIsInstance<Element>()
                .firstOrNull { it.localName == "body" }
        } ?: return emptyList()

        val blocks = mutableListOf<ContentBlock>()
        val children = body.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val elem = node as Element
            if (elem.localName != "p") continue

            val text = extractParagraphText(elem).trim()
            if (text.isEmpty()) continue

            val headingLevel = detectHeadingLevel(elem)
            if (headingLevel != null) {
                blocks.add(ContentBlock.Heading(headingLevel, text))
            } else {
                blocks.add(ContentBlock.Paragraph(text))
            }
        }

        if (blocks.isEmpty()) {
            blocks.add(ContentBlock.Paragraph("Belgede okunabilir metin bulunamadı."))
        }
        return blocks
    }

    private fun extractParagraphText(paragraph: Element): String {
        val sb = StringBuilder()
        val nodes = paragraph.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val child = nodes.item(i)
            if (child.nodeType != Node.ELEMENT_NODE) continue
            val elem = child as Element
            when (elem.localName) {
                "t" -> sb.append(elem.textContent)
                "tab" -> sb.append(' ')
                "br" -> sb.append('\n')
            }
        }
        return sb.toString()
    }

    private fun detectHeadingLevel(paragraph: Element): Int? {
        val nodes = paragraph.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val elem = nodes.item(i) as? Element ?: continue
            if (elem.localName == "pStyle") {
                val styleVal = elem.getAttributeNS("http://schemas.openxmlformats.org/wordprocessingml/2006/main", "val")
                    .ifEmpty { elem.getAttribute("w:val") }
                    .ifEmpty { elem.getAttribute("val") }
                    .lowercase()
                return when {
                    styleVal == "title" || styleVal == "heading1" || styleVal == "başlık1" || styleVal == "baslik1" -> 1
                    styleVal == "subtitle" || styleVal == "heading2" || styleVal == "başlık2" || styleVal == "baslik2" -> 2
                    styleVal.startsWith("heading") -> styleVal.removePrefix("heading").toIntOrNull()?.coerceIn(1, 4) ?: 2
                    styleVal.startsWith("başlık") || styleVal.startsWith("baslik") -> 2
                    else -> null
                }
            }
        }
        return null
    }

    private fun groupIntoChapters(
        blocks: List<ContentBlock>,
        fallbackTitle: String,
    ): List<BookChapter> {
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
        return if (chapters.isEmpty()) {
            listOf(BookChapter(0, fallbackTitle, listOf(ContentBlock.Paragraph("Boş belge."))))
        } else {
            chapters
        }
    }

    private fun parseXml(input: InputStream): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        return factory.newDocumentBuilder().parse(input)
    }

    private fun firstTextByLocalName(doc: Document, localName: String): String? {
        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val elem = nodes.item(i) as? Element ?: continue
            if (elem.localName == localName) {
                val text = elem.textContent?.trim()
                if (!text.isNullOrEmpty()) return text
            }
        }
        return null
    }
}
