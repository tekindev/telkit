package com.tekindev.telkit

import com.tekindev.telkit.data.parser.EpubBookParser
import com.tekindev.telkit.domain.export.Epub3Builder
import com.tekindev.telkit.domain.export.EpubChapter
import com.tekindev.telkit.domain.model.ContentBlock
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

class Epub3BuilderTest {

    private val fakePngCover = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x01, 0x02, 0x03, 0x04,
    )

    @Test
    fun mimetypeIsFirstAndStoredUncompressed() {
        val tempFile = File.createTempFile("telkit_epub_mime_", ".epub")
        try {
            Epub3Builder.build(
                title = "Deneme",
                author = "Tekindev",
                chapters = listOf(EpubChapter("Bölüm 1", "Merhaba dünya.")),
                coverBytes = fakePngCover,
                outputFile = tempFile,
            )

            ZipFile(tempFile).use { zip ->
                val entries = zip.entries().toList()
                assertTrue(entries.isNotEmpty())
                val first = entries.first()
                assertEquals("mimetype", first.name)
                assertEquals(ZipEntry.STORED, first.method)
                val mimeText = zip.getInputStream(first).use { it.readBytes().toString(Charsets.US_ASCII) }
                assertEquals("application/epub+zip", mimeText)
            }
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun buildThenParseRoundTripPreservesMetadataCoverAndContent() {
        val tempFile = File.createTempFile("telkit_epub_rt_", ".epub")
        try {
            Epub3Builder.build(
                title = "Gece & Yıldızlar <Roman>",
                author = "Ayşe Yılmaz",
                subtitle = "Bir yolculuk öyküsü",
                language = "tr",
                chapters = listOf(
                    EpubChapter(
                        title = "Bölüm 1: Başlangıç",
                        content = """
                            ## Alt Başlık
                            Gece **sessiz** ve *derindi*.
                            > Her yıldız bir hatıra taşır.
                            * * *
                            Sabah olduğunda şehir bambaşkaydı.
                        """.trimIndent(),
                    ),
                    EpubChapter(
                        title = "Bölüm 2: Dönüş",
                        content = "Kapıyı çaldı ve \"Merhaba\" dedi.",
                    ),
                ),
                coverBytes = fakePngCover,
                outputFile = tempFile,
            )

            val parsed = EpubBookParser().parse(tempFile, fallbackTitle = "Fallback")
            assertEquals("Gece & Yıldızlar <Roman>", parsed.title)
            assertEquals("Ayşe Yılmaz", parsed.author)
            assertNotNull(parsed.coverBytes)
            assertArrayEquals(fakePngCover, parsed.coverBytes)
            assertEquals(2, parsed.chapters.size)

            val ch1 = parsed.chapters[0]
            assertEquals("Bölüm 1: Başlangıç", ch1.title)
            assertTrue(ch1.blocks.any { it is ContentBlock.Heading && it.text == "Alt Başlık" })
            assertTrue(ch1.blocks.any { it is ContentBlock.Quote && it.text.contains("Her yıldız bir hatıra taşır.") })
            assertTrue(ch1.blocks.any { it is ContentBlock.Paragraph && it.text.contains("Gece sessiz ve derindi.") })
            assertTrue(ch1.blocks.any { it is ContentBlock.Paragraph && it.text.contains("Sabah olduğunda şehir bambaşkaydı.") })

            val ch2 = parsed.chapters[1]
            assertEquals("Bölüm 2: Dönüş", ch2.title)
            assertTrue(ch2.blocks.any { it is ContentBlock.Paragraph && it.text.contains("Merhaba") })
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun formatInlineXmlEscapesAndRendersBoldAndItalic() {
        val formatted = Epub3Builder.formatInlineXml("a < b & **kalın** ile *italik*")
        assertEquals("a &lt; b &amp; <strong>kalın</strong> ile <em>italik</em>", formatted)
    }
}
