package com.tekindev.telkit

import com.tekindev.telkit.data.tts.splitTextForTts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsChunkerTest {

    @Test
    fun splitTextForTts_blankReturnsEmpty() {
        assertTrue(splitTextForTts("   \n\t  ").isEmpty())
    }

    @Test
    fun splitTextForTts_shortTextReturnsSingleChunk() {
        val text = "Telkit ile kitaplarını rahatça dinleyebilirsin."
        assertEquals(listOf(text), splitTextForTts(text, maxChunkLength = 1500))
    }

    @Test
    fun splitTextForTts_longTextSplitsUnderLimitAndPreservesAllWords() {
        val sentence = "Bu uzun bir okuma paragrafıdır ve kelimelerin hiçbirinin kaybolmaması gerekir."
        val longText = (1..80).joinToString(" ") { "Cümle$it $sentence" }
        assertTrue(longText.length > 4000)

        val chunks = splitTextForTts(longText, maxChunkLength = 1500)
        assertTrue(chunks.size >= 3)
        chunks.forEach { chunk ->
            assertTrue("Chunk length ${chunk.length} exceeded 1500", chunk.length <= 1500)
            assertTrue(chunk.isNotBlank())
        }

        val originalWords = longText.split(Regex("\\s+")).filter { it.isNotBlank() }
        val chunkedWords = chunks.flatMap { it.split(Regex("\\s+")).filter { w -> w.isNotBlank() } }
        assertEquals(originalWords, chunkedWords)
    }

    @Test
    fun splitTextForTts_unbrokenLongWordStillSplitsCleanly() {
        val raw = "a".repeat(3200)
        val chunks = splitTextForTts(raw, maxChunkLength = 1000)
        assertEquals(4, chunks.size)
        assertEquals(raw, chunks.joinToString(""))
    }
}
