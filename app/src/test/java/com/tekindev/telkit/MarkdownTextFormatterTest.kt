package com.tekindev.telkit

import com.tekindev.telkit.domain.writing.MarkdownTextFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTextFormatterTest {

    @Test
    fun toggleBold_wrapsAndUnwrapsSelection() {
        val wrapped = MarkdownTextFormatter.toggleBold("Merhaba dünya", 8, 13)
        assertEquals("Merhaba **dünya**", wrapped.text)
        assertEquals(10, wrapped.selectionStart)
        assertEquals(15, wrapped.selectionEnd)

        val unwrapped = MarkdownTextFormatter.toggleBold(
            wrapped.text,
            wrapped.selectionStart,
            wrapped.selectionEnd,
        )
        assertEquals("Merhaba dünya", unwrapped.text)
        assertEquals(8, unwrapped.selectionStart)
        assertEquals(13, unwrapped.selectionEnd)
    }

    @Test
    fun toggleBold_emptySelectionPlacesCursorInside() {
        val result = MarkdownTextFormatter.toggleBold("abc", 3, 3)
        assertEquals("abc****", result.text)
        assertEquals(5, result.selectionStart)
        assertEquals(5, result.selectionEnd)
    }

    @Test
    fun toggleItalic_wrapsSelection() {
        val result = MarkdownTextFormatter.toggleItalic("Güzel gün", 0, 5)
        assertEquals("*Güzel* gün", result.text)
        assertEquals(1, result.selectionStart)
        assertEquals(6, result.selectionEnd)
    }

    @Test
    fun wrapTurkishQuotes_wrapsAndUnwraps() {
        val wrapped = MarkdownTextFormatter.wrapTurkishQuotes("Dedi ki Merhaba", 8, 15)
        assertEquals("Dedi ki “Merhaba”", wrapped.text)
        val unwrapped = MarkdownTextFormatter.wrapTurkishQuotes(
            wrapped.text,
            wrapped.selectionStart,
            wrapped.selectionEnd,
        )
        assertEquals("Dedi ki Merhaba", unwrapped.text)
    }

    @Test
    fun toggleHeading_andQuote_toggleLinePrefixes() {
        val heading = MarkdownTextFormatter.toggleHeading("İlk satır\nİkinci satır", 12, 12)
        assertEquals("İlk satır\n## İkinci satır", heading.text)
        val unHeading = MarkdownTextFormatter.toggleHeading(heading.text, heading.selectionStart, heading.selectionEnd)
        assertEquals("İlk satır\nİkinci satır", unHeading.text)

        val quote = MarkdownTextFormatter.toggleQuote("Alıntı cümlesi", 4, 4)
        assertEquals("> Alıntı cümlesi", quote.text)
        val unQuote = MarkdownTextFormatter.toggleQuote(quote.text, quote.selectionStart, quote.selectionEnd)
        assertEquals("Alıntı cümlesi", unQuote.text)
    }

    @Test
    fun insertDialogueDash_startsNewLineMidSentence() {
        val atStart = MarkdownTextFormatter.insertDialogueDash("", 0, 0)
        assertEquals("— ", atStart.text)
        val midSentence = MarkdownTextFormatter.insertDialogueDash("Kapı açıldı.", 12, 12)
        assertEquals("Kapı açıldı.\n— ", midSentence.text)
    }

    @Test
    fun insertSceneBreak_addsCleanBlankLines() {
        val result = MarkdownTextFormatter.insertSceneBreak("Birinci sahne.", 14, 14)
        assertEquals("Birinci sahne.\n\n* * *\n\n", result.text)
        assertTrue(result.selectionStart == result.text.length)
    }
}
