package com.tekindev.telkit

import com.tekindev.telkit.domain.export.Epub3Builder
import com.tekindev.telkit.domain.export.EpubChapter
import com.tekindev.telkit.domain.writing.DraftDocumentImporter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DraftDocumentImporterTest {

    @Test
    fun txtImportProducesEditableSingleChapter() {
        val tempFile = File.createTempFile("telkit_draft_txt_", ".txt")
        try {
            tempFile.writeText(
                "Birinci paragraf burada başlıyor.\n\nİkinci paragraf devam ediyor.",
                Charsets.UTF_8,
            )
            val imported = DraftDocumentImporter.parseFileForDraft(tempFile, "Benim_Hikayem.txt")
            assertEquals("Benim Hikayem", imported.title)
            assertTrue(imported.chapters.isNotEmpty())
            val joined = imported.chapters.joinToString("\n") { it.content }
            assertTrue(joined.contains("Birinci paragraf burada başlıyor."))
            assertTrue(joined.contains("İkinci paragraf devam ediyor."))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun markdownMultiSectionImportSplitsChaptersAndPreservesFormatting() {
        val raw = """
            # Gece Notları

            ## Bölüm 1: Rüzgar
            Hava **soğuk** ve *sessizdi*.
            > Uzaktan bir çan sesi geldi.

            ## Bölüm 2: Sabah
            Güneş tepelerin ardından doğdu.
        """.trimIndent()

        val imported = DraftDocumentImporter.parseMarkdownForDraft(raw, "Fallback")
        assertEquals("Gece Notları", imported.title)
        assertEquals(2, imported.chapters.size)
        assertEquals("Bölüm 1: Rüzgar", imported.chapters[0].title)
        assertTrue(imported.chapters[0].content.contains("**soğuk**"))
        assertTrue(imported.chapters[0].content.contains("*sessizdi*"))
        assertTrue(imported.chapters[0].content.contains("> Uzaktan bir çan sesi geldi."))
        assertEquals("Bölüm 2: Sabah", imported.chapters[1].title)
        assertTrue(imported.chapters[1].content.contains("Güneş tepelerin ardından doğdu."))
    }

    @Test
    fun epubImportPreservesMetadataCoverAndSkipsDuplicateTitleHeading() {
        val fakePng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x01, 0x02, 0x03, 0x04,
        )
        val tempFile = File.createTempFile("telkit_draft_epub_", ".epub")
        try {
            Epub3Builder.build(
                title = "Yıldız Haritası",
                author = "Deniz Kaya",
                chapters = listOf(
                    EpubChapter(
                        title = "Bölüm 1",
                        content = "## Giriş\nİlk satır burada.\n> Kısa bir alıntı.",
                    ),
                ),
                coverBytes = fakePng,
                outputFile = tempFile,
            )

            val imported = DraftDocumentImporter.parseFileForDraft(tempFile, "yildiz.epub")
            assertEquals("Yıldız Haritası", imported.title)
            assertEquals("Deniz Kaya", imported.author)
            assertNotNull(imported.coverBytes)
            assertArrayEquals(fakePng, imported.coverBytes)
            assertEquals(1, imported.chapters.size)
            val content = imported.chapters.single().content
            assertTrue(content.contains("## Giriş"))
            assertTrue(content.contains("İlk satır burada."))
            assertTrue(content.contains("> Kısa bir alıntı."))
            assertTrue(!content.startsWith("## Bölüm 1"))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun minimalDocxImportExtractsParagraphsCleanly() {
        val tempFile = File.createTempFile("telkit_draft_docx_", ".docx")
        try {
            val docXml = """
                <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                  <w:body>
                    <w:p><w:r><w:t>Merhaba Word belgesi.</w:t></w:r></w:p>
                    <w:p><w:r><w:t>Kaldığımız yerden devam ediyoruz.</w:t></w:r></w:p>
                  </w:body>
                </w:document>
            """.trimIndent()
            ZipOutputStream(FileOutputStream(tempFile)).use { zip ->
                zip.putNextEntry(ZipEntry("word/document.xml"))
                zip.write(docXml.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            val imported = DraftDocumentImporter.parseFileForDraft(tempFile, "Taslak_Metin.docx")
            assertEquals("Taslak Metin", imported.title)
            assertTrue(imported.chapters.isNotEmpty())
            val joined = imported.chapters.joinToString("\n") { it.content }
            assertTrue(joined.contains("Merhaba Word belgesi."))
            assertTrue(joined.contains("Kaldığımız yerden devam ediyoruz."))
        } finally {
            tempFile.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun legacyDocExtensionThrowsHelpfulTurkishError() {
        val tempFile = File.createTempFile("telkit_draft_doc_", ".doc")
        try {
            tempFile.writeText("dummy")
            try {
                DraftDocumentImporter.parseFileForDraft(tempFile, "eski_dosya.doc")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains(".docx"))
                throw e
            }
        } finally {
            tempFile.delete()
        }
    }
}
