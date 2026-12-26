package com.tekindev.telkit

import com.tekindev.telkit.data.logging.AppErrorLogger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorLoggerTest {

    @Test
    fun trimToMaxBytes_keepsSmallPayloadUnchanged() {
        val sample = "2026-12-26 [I] APP: ok\n".toByteArray(Charsets.UTF_8)
        val trimmed = AppErrorLogger.trimToMaxBytes(sample, maxBytes = 1024, keepBytes = 512)
        assertEquals(String(sample, Charsets.UTF_8), String(trimmed, Charsets.UTF_8))
    }

    @Test
    fun trimToMaxBytes_trimsOldestOnNewlineBoundaryUnderOneMb() {
        val line = "2026-12-26 12:00:00.000 [I] TTS: örnek teknik kayıt satırı\n"
        val sb = StringBuilder()
        var idx = 0
        while (sb.length < AppErrorLogger.MAX_LOG_BYTES + 120_000) {
            sb.append("satir=").append(idx++).append(' ').append(line)
        }
        val raw = sb.toString().toByteArray(Charsets.UTF_8)
        assertTrue(raw.size > AppErrorLogger.MAX_LOG_BYTES)

        val trimmed = AppErrorLogger.trimToMaxBytes(raw)
        assertTrue(trimmed.size <= AppErrorLogger.MAX_LOG_BYTES)
        val resultText = String(trimmed, Charsets.UTF_8)
        assertTrue(resultText.startsWith("satir="))
        assertTrue(resultText.endsWith("\n"))
        assertFalse(resultText.contains("satir=0 "))
    }

    @Test
    fun sanitizeMessage_redactsUrisAndPaths() {
        val raw = "Dosya açılamadı content://com.android.providers/books/42 ve file:///sdcard/kitap.pdf " +
            "ve /storage/emulated/0/Download/gizli.epub ve /data/user/0/dev.tekin.telkit/files/books/1.pdf"
        val sanitized = AppErrorLogger.sanitizeMessage(raw)
        assertFalse(sanitized.contains("content://"))
        assertFalse(sanitized.contains("file://"))
        assertFalse(sanitized.contains("/storage/"))
        assertFalse(sanitized.contains("/data/"))
        assertTrue(sanitized.contains("<path>"))
    }

    @Test
    fun sanitizeMessage_capsLengthAndFlattensNewlines() {
        val raw = ("satir1\nsatir2\r\n" + "a".repeat(500))
        val sanitized = AppErrorLogger.sanitizeMessage(raw)
        assertFalse(sanitized.contains('\n'))
        assertFalse(sanitized.contains('\r'))
        assertEquals(AppErrorLogger.MAX_MESSAGE_LENGTH + 3, sanitized.length)
        assertTrue(sanitized.endsWith("..."))
    }

    @Test
    fun supportEmail_usesGitHubEmail() {
        assertEquals("techbytekin@gmail.com", AppErrorLogger.SUPPORT_EMAIL)
    }

    @Test
    fun formatSize_formatsBytesKbAndMb() {
        assertEquals("0 B", AppErrorLogger.formatSize(0L))
        assertEquals("512 B", AppErrorLogger.formatSize(512L))
        assertTrue(AppErrorLogger.formatSize(2048L).contains("KB"))
        assertTrue(AppErrorLogger.formatSize(1_048_576L).contains("MB"))
    }
}
