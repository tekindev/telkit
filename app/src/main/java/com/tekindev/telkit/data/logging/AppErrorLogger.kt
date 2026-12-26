package com.tekindev.telkit.data.logging

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.tekindev.telkit.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppErrorLogger {
    const val MAX_LOG_BYTES: Int = 1_048_576 // 1 MB
    const val KEEP_BYTES_AFTER_TRIM: Int = 768 * 1024 // 768 KB
    const val MAX_MESSAGE_LENGTH: Int = 300
    const val SUPPORT_EMAIL: String = "techbytekin@gmail.com"

    private const val LOG_DIR_NAME = "logs"
    private const val LOG_FILE_NAME = "telkit_error.log"
    private const val EXPORT_DIR_NAME = "exports"
    private const val EXPORT_FILE_NAME = "telkit-hata-gunlugu.txt"

    private val lock = Any()
    private val pathRegex = Regex("""(content://\S+|file://\S+|/storage/\S+|/data/\S+|/emulated/\S+)""")
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    @Volatile
    private var logFile: File? = null

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var crashHandlerInstalled: Boolean = false

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        synchronized(lock) {
            val dir = File(app.filesDir, LOG_DIR_NAME).apply { mkdirs() }
            val file = File(dir, LOG_FILE_NAME)
            logFile = file
            trimFileLocked(file)
        }
    }

    fun installCrashHandler() {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                error(
                    tag = "CRASH",
                    message = "Yakalanmayan hata (thread=${thread.name})",
                    throwable = throwable,
                )
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun info(tag: String, message: String) {
        append(level = "I", tag = tag, message = message, throwable = null)
    }

    fun warn(tag: String, message: String) {
        append(level = "W", tag = tag, message = message, throwable = null)
    }

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        append(level = "E", tag = tag, message = message, throwable = throwable)
    }

    fun getLogSizeBytes(): Long = synchronized(lock) {
        val file = logFile ?: return 0L
        if (file.exists()) file.length() else 0L
    }

    fun formatSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> "${"%.1f".format(Locale("tr", "TR"), safe / 1024.0)} KB"
            else -> "${"%.2f".format(Locale("tr", "TR"), safe / (1024.0 * 1024.0))} MB"
        }
    }

    fun sanitizeMessage(raw: String): String {
        val flattened = raw
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace(pathRegex, "<path>")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (flattened.length > MAX_MESSAGE_LENGTH) {
            flattened.take(MAX_MESSAGE_LENGTH) + "..."
        } else {
            flattened
        }
    }

    fun trimToMaxBytes(
        bytes: ByteArray,
        maxBytes: Int = MAX_LOG_BYTES,
        keepBytes: Int = KEEP_BYTES_AFTER_TRIM,
    ): ByteArray {
        if (bytes.size <= maxBytes) return bytes
        val safeKeep = keepBytes.coerceIn(1, maxBytes)
        val startOffset = (bytes.size - safeKeep).coerceAtLeast(0)
        var cutIndex = startOffset
        // Advance to the next newline boundary so we don't keep a broken half-line
        while (cutIndex < bytes.size && bytes[cutIndex] != '\n'.code.toByte()) {
            cutIndex++
        }
        if (cutIndex < bytes.size && bytes[cutIndex] == '\n'.code.toByte()) {
            cutIndex++
        }
        if (cutIndex >= bytes.size) {
            cutIndex = startOffset
        }
        return bytes.copyOfRange(cutIndex, bytes.size)
    }

    fun clearLogs() {
        synchronized(lock) {
            val file = logFile ?: return
            runCatching {
                if (file.exists()) {
                    file.writeText("", Charsets.UTF_8)
                }
            }
        }
    }

    fun buildExportContent(context: Context): String {
        val app = context.applicationContext
        if (logFile == null) {
            init(app)
        }
        val defaultTtsEngine = runCatching {
            Settings.Secure.getString(app.contentResolver, "tts_default_synth")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "bilinmiyor"

        val header = buildString {
            appendLine("=== Telkit Hata Günlüğü ===")
            appendLine("Uygulama: Telkit v${BuildConfig.VERSION_NAME} (kod ${BuildConfig.VERSION_CODE})")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Cihaz: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Varsayılan TTS motoru: $defaultTtsEngine")
            appendLine("Gizlilik: Bu günlük hiçbir kitap veya belge içeriği barındırmaz.")
            appendLine("===========================")
            appendLine()
        }

        val logContent = synchronized(lock) {
            val file = logFile
            if (file != null && file.exists() && file.length() > 0L) {
                runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
            } else {
                ""
            }
        }

        val body = if (logContent.isBlank()) {
            "Henüz kayıtlı hata yok.\n"
        } else {
            logContent
        }
        return header + body
    }

    fun prepareExportFile(context: Context): File {
        val app = context.applicationContext
        val content = buildExportContent(app)
        val exportDir = File(app.cacheDir, EXPORT_DIR_NAME).apply { mkdirs() }
        val exportFile = File(exportDir, EXPORT_FILE_NAME)
        exportFile.writeText(content, Charsets.UTF_8)
        return exportFile
    }

    private fun append(level: String, tag: String, message: String, throwable: Throwable?) {
        val file = logFile ?: return
        val timestamp = synchronized(dateFormat) { dateFormat.format(Date()) }
        val safeTag = tag.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
        val safeMessage = sanitizeMessage(message)

        val entry = buildString {
            append(timestamp)
            append(" [")
            append(level)
            append("] ")
            append(safeTag)
            append(": ")
            appendLine(safeMessage)
            if (throwable != null) {
                val exMsg = throwable.message?.let { ": ${sanitizeMessage(it)}" } ?: ""
                append("  -> ")
                append(throwable.javaClass.name)
                appendLine(exMsg)
                throwable.stackTrace.take(12).forEach { frame ->
                    append("     at ")
                    appendLine(frame.toString())
                }
                val cause = throwable.cause
                if (cause != null && cause !== throwable) {
                    val causeMsg = cause.message?.let { ": ${sanitizeMessage(it)}" } ?: ""
                    append("  Caused by: ")
                    append(cause.javaClass.name)
                    appendLine(causeMsg)
                    cause.stackTrace.take(6).forEach { frame ->
                        append("     at ")
                        appendLine(frame.toString())
                    }
                }
            }
        }

        synchronized(lock) {
            runCatching {
                file.parentFile?.mkdirs()
                file.appendText(entry, Charsets.UTF_8)
                trimFileLocked(file)
            }
        }
    }

    private fun trimFileLocked(file: File) {
        if (!file.exists() || file.length() <= MAX_LOG_BYTES) return
        runCatching {
            val bytes = file.readBytes()
            val trimmed = trimToMaxBytes(bytes, MAX_LOG_BYTES, KEEP_BYTES_AFTER_TRIM)
            file.writeBytes(trimmed)
        }
    }
}
