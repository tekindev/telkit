package com.tekindev.telkit

import com.tekindev.telkit.domain.writing.WritingMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WritingMetricsTest {

    @Test
    fun analyze_emptyAndBlankText() {
        val empty = WritingMetrics.analyze("")
        assertEquals(0, empty.words)
        assertEquals(0, empty.characters)
        assertEquals(0, empty.paragraphs)
        assertEquals(0, empty.estimatedReadMinutes)

        val blank = WritingMetrics.analyze("   \n\t  ")
        assertEquals(0, blank.words)
        assertEquals(0, blank.paragraphs)
        assertEquals(0, blank.charactersNoSpaces)
    }

    @Test
    fun analyze_countsTurkishWordsAndIgnoresStandalonePunctuation() {
        val sample = """
            — İstanbul'da yağışlı bir akşam, çiçekçiler hâlâ açıktı.

            * * *

            Şair pencereden dışarı baktı — gülümsedi.
        """.trimIndent()

        val stats = WritingMetrics.analyze(sample)
        assertEquals(12, stats.words)
        assertEquals(2, stats.paragraphs)
        assertEquals(1, stats.estimatedReadMinutes)
    }

    @Test
    fun analyze_estimatesReadTimeForLongerText() {
        val text = (1..450).joinToString(" ") { "kelime$it" }
        val stats = WritingMetrics.analyze(text)
        assertEquals(450, stats.words)
        assertEquals(3, stats.estimatedReadMinutes)
        assertTrue(WritingMetrics.formatCompact(stats).contains("450 kelime"))
        assertTrue(WritingMetrics.formatCompact(stats).contains("~3 dk"))
    }
}
