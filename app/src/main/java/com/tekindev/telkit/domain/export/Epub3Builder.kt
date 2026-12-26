package com.tekindev.telkit.domain.export

import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class EpubChapter(
    val title: String,
    val content: String,
)

object Epub3Builder {
    private val MODIFIED_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
        .withZone(ZoneOffset.UTC)

    fun build(
        title: String,
        author: String,
        subtitle: String = "",
        language: String = "tr",
        chapters: List<EpubChapter>,
        coverBytes: ByteArray? = null,
        outputFile: File,
    ) {
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { out ->
            build(
                title = title,
                author = author,
                subtitle = subtitle,
                language = language,
                chapters = chapters,
                coverBytes = coverBytes,
                outputStream = out,
            )
        }
    }

    fun build(
        title: String,
        author: String,
        subtitle: String = "",
        language: String = "tr",
        chapters: List<EpubChapter>,
        coverBytes: ByteArray? = null,
        outputStream: OutputStream,
    ) {
        val safeTitle = title.trim().ifBlank { "Adsız Kitap" }
        val safeAuthor = author.trim().ifBlank { "Yazar" }
        val safeSubtitle = subtitle.trim()
        val safeLang = language.trim().ifBlank { "tr" }
        val safeChapters = if (chapters.isEmpty()) {
            listOf(EpubChapter(title = "Bölüm 1", content = ""))
        } else {
            chapters
        }
        val bookUid = "urn:uuid:${UUID.randomUUID()}"
        val modified = MODIFIED_FORMAT.format(Instant.now())
        val hasCover = coverBytes != null && coverBytes.isNotEmpty()
        val coverExt = if (hasCover && isJpeg(coverBytes!!)) "jpg" else "png"
        val coverMime = if (coverExt == "jpg") "image/jpeg" else "image/png"
        val coverFileName = "images/cover.$coverExt"

        ZipOutputStream(outputStream).use { zip ->
            // EPUB spec requires `mimetype` to be the very first entry, uncompressed (STORED).
            val mimeBytes = "application/epub+zip".toByteArray(Charsets.US_ASCII)
            val crc = CRC32().apply { update(mimeBytes) }.value
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                this.crc = crc
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mimeBytes)
            zip.closeEntry()

            writeTextEntry(zip, "META-INF/container.xml", buildContainerXml())
            writeTextEntry(zip, "OEBPS/style.css", buildStylesheet())

            if (hasCover) {
                writeBinaryEntry(zip, "OEBPS/$coverFileName", coverBytes!!)
                writeTextEntry(zip, "OEBPS/cover.xhtml", buildCoverXhtml(safeTitle, coverFileName))
            }

            safeChapters.forEachIndexed { index, chapter ->
                val fileName = chapterFileName(index)
                writeTextEntry(
                    zip,
                    "OEBPS/$fileName",
                    buildChapterXhtml(
                        chapterTitle = chapter.title.trim().ifBlank { "Bölüm ${index + 1}" },
                        content = chapter.content,
                        language = safeLang,
                    ),
                )
            }

            writeTextEntry(
                zip,
                "OEBPS/nav.xhtml",
                buildNavXhtml(safeTitle, safeLang, safeChapters),
            )

            writeTextEntry(
                zip,
                "OEBPS/content.opf",
                buildContentOpf(
                    uid = bookUid,
                    title = safeTitle,
                    subtitle = safeSubtitle,
                    author = safeAuthor,
                    language = safeLang,
                    modified = modified,
                    chapterCount = safeChapters.size,
                    hasCover = hasCover,
                    coverFileName = coverFileName,
                    coverMime = coverMime,
                ),
            )
        }
    }

    private fun chapterFileName(index: Int): String =
        "chapter_%03d.xhtml".format(index + 1)

    private fun buildContainerXml(): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
          <rootfiles>
            <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
          </rootfiles>
        </container>
    """.trimIndent().trimStart() + "\n"

    private fun buildStylesheet(): String = """
        body {
          font-family: Georgia, serif;
          line-height: 1.65;
          margin: 1.2em;
          color: #1f1b17;
        }
        h1 {
          font-size: 1.6em;
          margin: 0.4em 0 0.8em;
          line-height: 1.25;
        }
        h2 {
          font-size: 1.25em;
          margin: 1.2em 0 0.5em;
        }
        h3 {
          font-size: 1.1em;
          margin: 1em 0 0.4em;
        }
        p {
          margin: 0 0 0.85em;
          text-align: justify;
        }
        blockquote {
          margin: 1em 0;
          padding: 0.4em 1em;
          border-left: 3px solid #b3472a;
          font-style: italic;
          color: #443b33;
        }
        .scene-break {
          text-align: center;
          margin: 1.5em 0;
          letter-spacing: 0.35em;
          color: #6b5e52;
        }
        .cover-wrap {
          text-align: center;
          margin: 0;
          padding: 0;
        }
        .cover-wrap img {
          max-width: 100%;
          max-height: 100%;
        }
    """.trimIndent() + "\n"

    private fun buildCoverXhtml(title: String, coverFileName: String): String = """
        <?xml version="1.0" encoding="UTF-8"?>
        <!DOCTYPE html>
        <html xmlns="http://www.w3.org/1999/xhtml" xml:lang="tr" lang="tr">
        <head>
          <meta charset="UTF-8"/>
          <title>${escapeXml(title)}</title>
          <link rel="stylesheet" type="text/css" href="style.css"/>
        </head>
        <body>
          <div class="cover-wrap">
            <img src="${escapeXml(coverFileName)}" alt="${escapeXml(title)} kapağı"/>
          </div>
        </body>
        </html>
    """.trimIndent().trimStart() + "\n"

    private fun buildNavXhtml(
        title: String,
        language: String,
        chapters: List<EpubChapter>,
    ): String {
        val items = chapters.mapIndexed { idx, ch ->
            val label = ch.title.trim().ifBlank { "Bölüm ${idx + 1}" }
            "      <li><a href=\"${chapterFileName(idx)}\">${escapeXml(label)}</a></li>"
        }.joinToString("\n")
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<!DOCTYPE html>")
            appendLine("<html xmlns=\"http://www.w3.org/1999/xhtml\" xmlns:epub=\"http://www.idpf.org/2007/ops\" xml:lang=\"${escapeXml(language)}\" lang=\"${escapeXml(language)}\">")
            appendLine("<head>")
            appendLine("  <meta charset=\"UTF-8\"/>")
            appendLine("  <title>İçindekiler — ${escapeXml(title)}</title>")
            appendLine("  <link rel=\"stylesheet\" type=\"text/css\" href=\"style.css\"/>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("  <nav epub:type=\"toc\" id=\"toc\">")
            appendLine("    <h1>İçindekiler</h1>")
            appendLine("    <ol>")
            appendLine(items)
            appendLine("    </ol>")
            appendLine("  </nav>")
            appendLine("</body>")
            appendLine("</html>")
        }
    }

    private fun buildContentOpf(
        uid: String,
        title: String,
        subtitle: String,
        author: String,
        language: String,
        modified: String,
        chapterCount: Int,
        hasCover: Boolean,
        coverFileName: String,
        coverMime: String,
    ): String {
        val manifestItems = StringBuilder()
        manifestItems.appendLine("    <item id=\"nav\" href=\"nav.xhtml\" media-type=\"application/xhtml+xml\" properties=\"nav\"/>")
        manifestItems.appendLine("    <item id=\"style\" href=\"style.css\" media-type=\"text/css\"/>")
        if (hasCover) {
            manifestItems.appendLine(
                "    <item id=\"cover-image\" href=\"${escapeXml(coverFileName)}\" media-type=\"$coverMime\" properties=\"cover-image\"/>",
            )
            manifestItems.appendLine(
                "    <item id=\"cover-page\" href=\"cover.xhtml\" media-type=\"application/xhtml+xml\"/>",
            )
        }
        val spineItems = StringBuilder()
        if (hasCover) {
            spineItems.appendLine("    <itemref idref=\"cover-page\"/>")
        }
        for (i in 0 until chapterCount) {
            val id = "chapter_%03d".format(i + 1)
            val fileName = chapterFileName(i)
            manifestItems.appendLine("    <item id=\"$id\" href=\"$fileName\" media-type=\"application/xhtml+xml\"/>")
            spineItems.appendLine("    <itemref idref=\"$id\"/>")
        }
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"3.0\" unique-identifier=\"bookid\">")
            appendLine("  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">")
            appendLine("    <dc:identifier id=\"bookid\">${escapeXml(uid)}</dc:identifier>")
            appendLine("    <dc:title>${escapeXml(title)}</dc:title>")
            appendLine("    <dc:creator>${escapeXml(author)}</dc:creator>")
            appendLine("    <dc:language>${escapeXml(language)}</dc:language>")
            if (subtitle.isNotBlank()) {
                appendLine("    <dc:description>${escapeXml(subtitle)}</dc:description>")
            }
            appendLine("    <meta property=\"dcterms:modified\">$modified</meta>")
            if (hasCover) {
                appendLine("    <meta name=\"cover\" content=\"cover-image\"/>")
            }
            appendLine("  </metadata>")
            appendLine("  <manifest>")
            appendLine(manifestItems.toString().trimEnd())
            appendLine("  </manifest>")
            appendLine("  <spine>")
            appendLine(spineItems.toString().trimEnd())
            appendLine("  </spine>")
            appendLine("</package>")
        }
    }

    private fun buildChapterXhtml(
        chapterTitle: String,
        content: String,
        language: String,
    ): String {
        val bodyHtml = convertMarkdownLinesToXhtml(content)
        return buildString {
            appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
            appendLine("<!DOCTYPE html>")
            appendLine("<html xmlns=\"http://www.w3.org/1999/xhtml\" xml:lang=\"${escapeXml(language)}\" lang=\"${escapeXml(language)}\">")
            appendLine("<head>")
            appendLine("  <meta charset=\"UTF-8\"/>")
            appendLine("  <title>${escapeXml(chapterTitle)}</title>")
            appendLine("  <link rel=\"stylesheet\" type=\"text/css\" href=\"style.css\"/>")
            appendLine("</head>")
            appendLine("<body>")
            appendLine("  <h1>${escapeXml(chapterTitle)}</h1>")
            appendLine(bodyHtml)
            appendLine("</body>")
            appendLine("</html>")
        }
    }

    internal fun convertMarkdownLinesToXhtml(content: String): String {
        val normalized = content.replace("\r\n", "\n").replace('\r', '\n')
        val lines = normalized.split('\n')
        val sb = StringBuilder()
        var hasContent = false

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            hasContent = true
            when {
                isSceneBreak(line) -> {
                    sb.appendLine("  <p class=\"scene-break\">* * *</p>")
                }
                line.startsWith("### ") -> {
                    sb.appendLine("  <h3>${formatInlineXml(line.removePrefix("### ").trim())}</h3>")
                }
                line.startsWith("## ") -> {
                    sb.appendLine("  <h2>${formatInlineXml(line.removePrefix("## ").trim())}</h2>")
                }
                line.startsWith("# ") -> {
                    sb.appendLine("  <h2>${formatInlineXml(line.removePrefix("# ").trim())}</h2>")
                }
                line.startsWith("> ") -> {
                    sb.appendLine("  <blockquote><p>${formatInlineXml(line.removePrefix("> ").trim())}</p></blockquote>")
                }
                else -> {
                    sb.appendLine("  <p>${formatInlineXml(line)}</p>")
                }
            }
        }
        if (!hasContent) {
            sb.appendLine("  <p></p>")
        }
        return sb.toString().trimEnd()
    }

    private fun isSceneBreak(line: String): Boolean {
        val compact = line.replace(" ", "")
        return compact == "***" || compact == "---" || compact == "* * *"
    }

    private val BOLD_REGEX = Regex("\\*\\*(.+?)\\*\\*")
    private val ITALIC_REGEX = Regex("(?<!\\*)\\*([^*]+?)\\*(?!\\*)")

    internal fun formatInlineXml(rawText: String): String {
        val escaped = escapeXml(rawText)
        val withBold = BOLD_REGEX.replace(escaped) { "<strong>${it.groupValues[1]}</strong>" }
        return ITALIC_REGEX.replace(withBold) { "<em>${it.groupValues[1]}</em>" }
    }

    internal fun escapeXml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    private fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()

    private fun writeTextEntry(zip: ZipOutputStream, name: String, content: String) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        writeBinaryEntry(zip, name, bytes)
    }

    private fun writeBinaryEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }
}
