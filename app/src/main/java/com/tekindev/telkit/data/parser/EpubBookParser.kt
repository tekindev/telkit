package com.tekindev.telkit.data.parser

import com.tekindev.telkit.domain.model.BookChapter
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import org.jsoup.Jsoup
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

class EpubBookParser : BookParser {
    override fun parse(file: File, fallbackTitle: String): ParsedBook {
        ZipFile(file).use { zip ->
            val opfPath = findOpfPath(zip)
                ?: return fallbackBook(fallbackTitle, "EPUB OPF dosyası bulunamadı.")

            val opfEntry = zip.findEntryFlexible(opfPath)
                ?: return fallbackBook(fallbackTitle, "EPUB paket dosyası okunamadı.")

            val opfDir = opfPath.substringBeforeLast('/', "")
            val opfDoc = zip.getInputStream(opfEntry).use { parseXml(it) }

            val title = firstTextByLocalName(opfDoc, "title") ?: fallbackTitle
            val author = firstTextByLocalName(opfDoc, "creator") ?: "Bilinmeyen Yazar"

            val manifest = mutableMapOf<String, ManifestItem>()
            var coverItemId: String? = null
            var coverItemHref: String? = null

            val allElements = opfDoc.getElementsByTagName("*")
            for (i in 0 until allElements.length) {
                val elem = allElements.item(i) as? Element ?: continue
                when (elem.localName) {
                    "meta" -> {
                        if (elem.getAttribute("name").equals("cover", ignoreCase = true)) {
                            coverItemId = elem.getAttribute("content").takeIf { it.isNotBlank() }
                        }
                    }
                    "item" -> {
                        val id = elem.getAttribute("id")
                        val href = elem.getAttribute("href")
                        val mediaType = elem.getAttribute("media-type")
                        val properties = elem.getAttribute("properties")
                        if (id.isNotBlank() && href.isNotBlank()) {
                            manifest[id] = ManifestItem(id, href, mediaType, properties)
                            if (properties.contains("cover-image", ignoreCase = true)) {
                                coverItemHref = href
                            }
                        }
                    }
                }
            }

            if (coverItemHref == null && coverItemId != null) {
                coverItemHref = manifest[coverItemId]?.href
            }

            val coverBytes = coverItemHref?.let { href ->
                val resolved = resolvePath(opfDir, href)
                zip.findEntryFlexible(resolved)?.let { entry ->
                    runCatching { zip.getInputStream(entry).use { it.readBytes() } }.getOrNull()
                }
            }

            val spineIds = mutableListOf<String>()
            for (i in 0 until allElements.length) {
                val elem = allElements.item(i) as? Element ?: continue
                if (elem.localName == "itemref") {
                    val idRef = elem.getAttribute("idref")
                    if (idRef.isNotBlank()) spineIds.add(idRef)
                }
            }

            val chapters = mutableListOf<BookChapter>()
            for (idRef in spineIds) {
                val item = manifest[idRef] ?: continue
                if (!item.mediaType.contains("html", ignoreCase = true) &&
                    !item.mediaType.contains("xml", ignoreCase = true) &&
                    !item.href.endsWith(".xhtml", ignoreCase = true) &&
                    !item.href.endsWith(".html", ignoreCase = true)
                ) {
                    continue
                }
                val entry = zip.findEntryFlexible(resolvePath(opfDir, item.href)) ?: continue
                val html = zip.getInputStream(entry).use { it.bufferedReader(Charsets.UTF_8).readText() }
                val blocks = extractHtmlBlocks(html)
                if (blocks.isEmpty()) continue

                val chapterTitle = blocks.filterIsInstance<ContentBlock.Heading>()
                    .firstOrNull()?.text
                    ?.takeIf { it.isNotBlank() }
                    ?: Jsoup.parse(html).title().takeIf { it.isNotBlank() }
                    ?: "Bölüm ${chapters.size + 1}"

                chapters.add(
                    BookChapter(
                        index = chapters.size,
                        title = chapterTitle,
                        blocks = blocks,
                    ),
                )
            }

            if (chapters.isEmpty()) {
                return fallbackBook(title, "EPUB içinde okunabilir bölüm bulunamadı.")
                    .copy(author = author, coverBytes = coverBytes)
            }

            return ParsedBook(
                title = title,
                author = author,
                format = BookFormat.EPUB,
                chapters = chapters,
                coverBytes = coverBytes,
            )
        }
    }

    private fun extractHtmlBlocks(html: String): List<ContentBlock> {
        val doc = Jsoup.parse(html)
        val body = doc.body() ?: return emptyList()
        val blocks = mutableListOf<ContentBlock>()

        val elements = body.select("h1, h2, h3, h4, blockquote, p, li")
        for (el in elements) {
            // Skip nested paragraphs inside blockquote to avoid duplicate reading
            if (el.tagName() == "p" && el.parents().any { it.tagName() == "blockquote" }) continue
            val text = el.text().replace(Regex("\\s+"), " ").trim()
            if (text.isEmpty()) continue
            when (el.tagName().lowercase()) {
                "h1" -> blocks.add(ContentBlock.Heading(1, text))
                "h2" -> blocks.add(ContentBlock.Heading(2, text))
                "h3" -> blocks.add(ContentBlock.Heading(3, text))
                "h4" -> blocks.add(ContentBlock.Heading(4, text))
                "blockquote" -> blocks.add(ContentBlock.Quote(text))
                "li" -> blocks.add(ContentBlock.Paragraph("• $text"))
                else -> blocks.add(ContentBlock.Paragraph(text))
            }
        }

        if (blocks.isEmpty()) {
            val fallback = body.text().replace(Regex("\\s+"), " ").trim()
            if (fallback.isNotEmpty()) {
                blocks.add(ContentBlock.Paragraph(fallback))
            }
        }
        return blocks
    }

    private fun findOpfPath(zip: ZipFile): String? {
        val containerEntry = zip.findEntryFlexible("META-INF/container.xml") ?: return null
        val doc = zip.getInputStream(containerEntry).use { parseXml(it) }
        val nodes = doc.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val elem = nodes.item(i) as? Element ?: continue
            if (elem.localName == "rootfile") {
                val path = elem.getAttribute("full-path")
                if (path.isNotBlank()) return path
            }
        }
        return null
    }

    private fun resolvePath(baseDir: String, relativeHref: String): String {
        val cleanHref = relativeHref.substringBefore('#').substringBefore('?')
        val combined = if (baseDir.isBlank()) cleanHref else "$baseDir/$cleanHref"
        val segments = mutableListOf<String>()
        for (part in combined.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
                else -> segments.add(part)
            }
        }
        return segments.joinToString("/")
    }

    private fun ZipFile.findEntryFlexible(path: String): ZipEntry? {
        getEntry(path)?.let { return it }
        val decoded = runCatching { java.net.URLDecoder.decode(path, "UTF-8") }.getOrNull()
        if (decoded != null) {
            getEntry(decoded)?.let { return it }
        }
        val lower = path.lowercase()
        return entries().asSequence().firstOrNull { it.name.lowercase() == lower }
    }

    private fun parseXml(input: InputStream): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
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

    private fun fallbackBook(title: String, message: String) = ParsedBook(
        title = title,
        author = "Bilinmeyen Yazar",
        format = BookFormat.EPUB,
        chapters = listOf(
            BookChapter(0, title, listOf(ContentBlock.Paragraph(message))),
        ),
    )

    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String,
    )
}
