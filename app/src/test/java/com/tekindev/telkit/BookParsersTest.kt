package com.tekindev.telkit

import com.tekindev.telkit.data.parser.DocxBookParser
import com.tekindev.telkit.data.parser.EpubBookParser
import com.tekindev.telkit.data.parser.TxtBookParser
import com.tekindev.telkit.domain.model.BookFormat
import com.tekindev.telkit.domain.model.ContentBlock
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BookParsersTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun txtParserReadsUtf8MarkdownAndChapters() {
        val file = tempFolder.newFile("roman.txt")
        file.writeText(
            """
            # Birinci Bölüm
            İlk paragraf metni burada başlıyor.
            İkinci satır aynı paragrafta birleşmeli.

            > Güzel bir alıntı cümlesi.

            # İkinci Bölüm
            İkinci bölümün içeriği.
            """.trimIndent(),
            Charsets.UTF_8,
        )

        val parsed = TxtBookParser().parse(file, fallbackTitle = "roman")
        assertEquals(BookFormat.TXT, parsed.format)
        assertEquals("Birinci Bölüm", parsed.title)
        assertEquals(2, parsed.chapters.size)
        assertTrue(parsed.chapters[0].blocks.any { it is ContentBlock.Quote })
        assertTrue(
            parsed.chapters[0].blocks
                .filterIsInstance<ContentBlock.Paragraph>()
                .any { it.text.contains("İlk paragraf metni burada başlıyor. İkinci satır") },
        )
    }

    @Test
    fun txtParserHandlesTurkishWindows1254Encoding() {
        val file = tempFolder.newFile("turkce.txt")
        val content = "İstanbul'da yağışlı bir akşam, çiçekçiler ve öğretmenler."
        file.writeBytes(content.toByteArray(Charset.forName("windows-1254")))

        val parsed = TxtBookParser().parse(file, fallbackTitle = "Türkçe")
        val firstPara = parsed.chapters.first().blocks.filterIsInstance<ContentBlock.Paragraph>().first()
        assertEquals(content, firstPara.text)
    }

    @Test
    fun docxParserExtractsMetadataHeadingsAndParagraphs() {
        val file = tempFolder.newFile("ornek.docx")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.addText(
                "docProps/core.xml",
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
                    xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Örnek Word Kitabı</dc:title>
                    <dc:creator>Cumali Tekin</dc:creator>
                </cp:coreProperties>
                """.trimIndent(),
            )
            zip.addText(
                "word/document.xml",
                """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:body>
                        <w:p>
                            <w:pPr><w:pStyle w:val="Heading1"/></w:pPr>
                            <w:r><w:t>Giriş</w:t></w:r>
                        </w:p>
                        <w:p>
                            <w:r><w:t>Merhaba Telkit dünyası.</w:t></w:r>
                        </w:p>
                    </w:body>
                </w:document>
                """.trimIndent(),
            )
        }

        val parsed = DocxBookParser().parse(file, fallbackTitle = "ornek")
        assertEquals(BookFormat.DOCX, parsed.format)
        assertEquals("Örnek Word Kitabı", parsed.title)
        assertEquals("Cumali Tekin", parsed.author)
        assertEquals(1, parsed.chapters.size)
        assertEquals(ContentBlock.Heading(1, "Giriş"), parsed.chapters[0].blocks[0])
        assertEquals(ContentBlock.Paragraph("Merhaba Telkit dünyası."), parsed.chapters[0].blocks[1])
    }

    @Test
    fun epubParserExtractsMetadataChaptersAndCover() {
        val fakeCover = byteArrayOf(1, 2, 3, 4, 5, 6)
        val file = tempFolder.newFile("kitap.epub")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.addText(
                "META-INF/container.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles>
                        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                    </rootfiles>
                </container>
                """.trimIndent(),
            )
            zip.addText(
                "OEBPS/content.opf",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>Erişilebilir EPUB</dc:title>
                        <dc:creator>Telkit Ekibi</dc:creator>
                    </metadata>
                    <manifest>
                        <item id="cover" href="images/cover.png" media-type="image/png" properties="cover-image"/>
                        <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
                    </manifest>
                    <spine>
                        <itemref idref="ch1"/>
                    </spine>
                </package>
                """.trimIndent(),
            )
            zip.addBytes("OEBPS/images/cover.png", fakeCover)
            zip.addText(
                "OEBPS/ch1.xhtml",
                """
                <html xmlns="http://www.w3.org/1999/xhtml">
                    <head><title>Bölüm 1</title></head>
                    <body>
                        <h1>Bölüm 1: Şafak</h1>
                        <p>Sabah güneşi sayfaları aydınlattı.</p>
                        <blockquote>Kitaplar zamana direnir.</blockquote>
                    </body>
                </html>
                """.trimIndent(),
            )
        }

        val parsed = EpubBookParser().parse(file, fallbackTitle = "kitap")
        assertEquals(BookFormat.EPUB, parsed.format)
        assertEquals("Erişilebilir EPUB", parsed.title)
        assertEquals("Telkit Ekibi", parsed.author)
        assertArrayEquals(fakeCover, parsed.coverBytes)
        assertEquals(1, parsed.chapters.size)
        assertEquals("Bölüm 1: Şafak", parsed.chapters[0].title)
        assertTrue(parsed.chapters[0].blocks.contains(ContentBlock.Quote("Kitaplar zamana direnir.")))
    }

    @Test
    fun epubParserAcceptsEpub2DoctypeDeclarations() {
        val file = tempFolder.newFile("epub2.epub")
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.addText(
                "META-INF/container.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE container PUBLIC "-//W3C//DTD XHTML 1.1//EN" "http://www.w3.org/TR/xhtml11/DTD/xhtml11.dtd">
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles>
                        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                    </rootfiles>
                </container>
                """.trimIndent(),
            )
            zip.addText(
                "OEBPS/content.opf",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE package [<!ELEMENT package ANY>]>
                <package xmlns="http://www.idpf.org/2007/opf" version="2.0">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>EPUB 2 Test</dc:title>
                        <dc:creator>Yazar</dc:creator>
                    </metadata>
                    <manifest>
                        <item id="ch1" href="ch1.xhtml" media-type="application/xhtml+xml"/>
                    </manifest>
                    <spine>
                        <itemref idref="ch1"/>
                    </spine>
                </package>
                """.trimIndent(),
            )
            zip.addText(
                "OEBPS/ch1.xhtml",
                """
                <html xmlns="http://www.w3.org/1999/xhtml">
                    <body>
                        <h1>Bölüm 1</h1>
                        <p>Eski EPUB 2 dosyası sorunsuz açılmalı.</p>
                    </body>
                </html>
                """.trimIndent(),
            )
        }

        val parsed = EpubBookParser().parse(file, fallbackTitle = "epub2")
        assertEquals("EPUB 2 Test", parsed.title)
        assertEquals("Yazar", parsed.author)
        assertEquals(1, parsed.chapters.size)
        assertTrue(
            parsed.chapters[0].blocks.contains(ContentBlock.Paragraph("Eski EPUB 2 dosyası sorunsuz açılmalı.")),
        )
    }

    private fun ZipOutputStream.addText(entryName: String, content: String) {
        addBytes(entryName, content.toByteArray(Charsets.UTF_8))
    }

    private fun ZipOutputStream.addBytes(entryName: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(entryName))
        write(bytes)
        closeEntry()
    }
}
