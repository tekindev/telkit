package com.tekindev.telkit.domain.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.tekindev.telkit.data.local.DraftBookEntity
import com.tekindev.telkit.data.local.DraftChapterEntity
import java.io.File
import java.io.OutputStream
import kotlin.math.max

object DraftBookExporter {
    private const val PDF_WIDTH = 595
    private const val PDF_HEIGHT = 842
    private const val MARGIN_HORIZONTAL = 52f
    private const val MARGIN_TOP = 58f
    private const val MARGIN_BOTTOM = 60f

    fun readCoverBytes(book: DraftBookEntity): ByteArray? {
        val path = book.coverPath?.takeIf { it.isNotBlank() } ?: return null
        val file = File(path)
        if (!file.exists() || !file.isFile) return null
        return runCatching { file.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun exportAsEpub(
        book: DraftBookEntity,
        chapters: List<DraftChapterEntity>,
        outputStream: OutputStream,
    ) {
        val epubChapters = chapters
            .sortedBy { it.orderIndex }
            .map { EpubChapter(title = it.title, content = it.content) }
        Epub3Builder.build(
            title = book.title,
            author = book.author,
            subtitle = book.subtitle,
            language = "tr",
            chapters = epubChapters,
            coverBytes = readCoverBytes(book),
            outputStream = outputStream,
        )
    }

    fun prepareTempEpubFile(
        context: Context,
        book: DraftBookEntity,
        chapters: List<DraftChapterEntity>,
    ): File {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, suggestedFileName(book.title, "epub"))
        val epubChapters = chapters
            .sortedBy { it.orderIndex }
            .map { EpubChapter(title = it.title, content = it.content) }
        Epub3Builder.build(
            title = book.title,
            author = book.author,
            subtitle = book.subtitle,
            language = "tr",
            chapters = epubChapters,
            coverBytes = readCoverBytes(book),
            outputFile = file,
        )
        return file
    }

    fun exportAsPdf(
        book: DraftBookEntity,
        chapters: List<DraftChapterEntity>,
        outputStream: OutputStream,
    ) {
        val document = PdfDocument()
        try {
            var pageNumber = 1
            // Page 1: Cover page
            val coverPageInfo = PdfDocument.PageInfo.Builder(PDF_WIDTH, PDF_HEIGHT, pageNumber).create()
            val coverPage = document.startPage(coverPageInfo)
            drawPdfCoverPage(coverPage.canvas, book)
            document.finishPage(coverPage)

            val contentWidth = (PDF_WIDTH - MARGIN_HORIZONTAL * 2).toInt()
            val maxY = PDF_HEIGHT - MARGIN_BOTTOM

            val chapterTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F1B17")
                textSize = 20f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2A241E")
                textSize = 12f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F1B17")
                textSize = 14f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4E4339")
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }
            val scenePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A6B5E")
                textSize = 12f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val quoteBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#B3472A")
                strokeWidth = 2.5f
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D5C8B9")
                strokeWidth = 1f
            }
            val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A6B5E")
                textSize = 10f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }

            val orderedChapters = chapters.sortedBy { it.orderIndex }.ifEmpty {
                listOf(
                    DraftChapterEntity(
                        draftBookId = book.id,
                        orderIndex = 0,
                        title = "Bölüm 1",
                        content = "",
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }

            var currentPage: PdfDocument.Page? = null
            var canvas: Canvas? = null
            var cursorY = MARGIN_TOP

            fun startNewContentPage() {
                currentPage?.let { page ->
                    drawPageNumber(page.canvas, pageNumber, pageNumPaint)
                    document.finishPage(page)
                }
                pageNumber++
                val info = PdfDocument.PageInfo.Builder(PDF_WIDTH, PDF_HEIGHT, pageNumber).create()
                val page = document.startPage(info)
                page.canvas.drawColor(Color.parseColor("#FCF9F4"))
                currentPage = page
                canvas = page.canvas
                cursorY = MARGIN_TOP
            }

            for (chapter in orderedChapters) {
                startNewContentPage()

                val titleLayout = StaticLayout.Builder
                    .obtain(chapter.title.ifBlank { "Bölüm" }, 0, chapter.title.ifBlank { "Bölüm" }.length, chapterTitlePaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.15f)
                    .build()
                canvas?.let { c ->
                    c.save()
                    c.translate(MARGIN_HORIZONTAL, cursorY)
                    titleLayout.draw(c)
                    c.restore()
                }
                cursorY += titleLayout.height + 10f
                canvas?.drawLine(MARGIN_HORIZONTAL, cursorY, PDF_WIDTH - MARGIN_HORIZONTAL, cursorY, dividerPaint)
                cursorY += 22f

                val lines = chapter.content
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .split('\n')

                for (rawLine in lines) {
                    val trimmed = rawLine.trim()
                    if (trimmed.isEmpty()) continue

                    val isScene = trimmed.replace(" ", "").let { it == "***" || it == "---" }
                    val isSubheading = trimmed.startsWith("## ") || trimmed.startsWith("### ") || trimmed.startsWith("# ")
                    val isQuote = trimmed.startsWith("> ")

                    val displayText = when {
                        isScene -> "*  *  *"
                        isSubheading -> stripMarkdownInline(trimmed.trimStart('#').trim())
                        isQuote -> stripMarkdownInline(trimmed.removePrefix("> ").trim())
                        else -> stripMarkdownInline(trimmed)
                    }
                    val paint = when {
                        isScene -> scenePaint
                        isSubheading -> headingPaint
                        isQuote -> quotePaint
                        else -> bodyPaint
                    }
                    val indentLeft = if (isQuote) 16f else 0f
                    val availableWidth = (contentWidth - indentLeft).toInt().coerceAtLeast(100)
                    val alignment = if (isScene) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL

                    val layout = StaticLayout.Builder
                        .obtain(displayText, 0, displayText.length, paint, availableWidth)
                        .setAlignment(alignment)
                        .setLineSpacing(2.5f, 1.32f)
                        .build()

                    val spacingAfter = when {
                        isScene -> 16f
                        isSubheading -> 8f
                        else -> 11f
                    }

                    var startLine = 0
                    while (startLine < layout.lineCount) {
                        val remainingHeight = maxY - cursorY
                        val lineHeightEstimate = (layout.getLineBottom(startLine) - layout.getLineTop(startLine)).toFloat()
                        if (remainingHeight < lineHeightEstimate + 4f) {
                            startNewContentPage()
                        }

                        val availableNow = maxY - cursorY
                        var endLine = startLine
                        val startTop = layout.getLineTop(startLine)
                        while (endLine < layout.lineCount) {
                            val bottomRel = layout.getLineBottom(endLine) - startTop
                            if (bottomRel <= availableNow || endLine == startLine) {
                                endLine++
                            } else {
                                break
                            }
                        }

                        val chunkHeight = (layout.getLineBottom(endLine - 1) - startTop).toFloat()
                        val chunkStart = layout.getLineStart(startLine)
                        val chunkEnd = layout.getLineEnd(endLine - 1)

                        canvas?.let { c ->
                            if (isQuote) {
                                c.drawLine(
                                    MARGIN_HORIZONTAL + 4f,
                                    cursorY + 2f,
                                    MARGIN_HORIZONTAL + 4f,
                                    cursorY + chunkHeight - 2f,
                                    quoteBarPaint,
                                )
                            }
                            c.save()
                            c.translate(MARGIN_HORIZONTAL + indentLeft, cursorY - startTop)
                            c.clipRect(0f, startTop.toFloat(), availableWidth.toFloat(), (startTop + chunkHeight + 2f))
                            layout.draw(c)
                            c.restore()
                        }

                        cursorY += chunkHeight
                        startLine = endLine
                        if (chunkStart == chunkEnd) break
                    }
                    cursorY += spacingAfter
                }
            }

            currentPage?.let { page ->
                drawPageNumber(page.canvas, pageNumber, pageNumPaint)
                document.finishPage(page)
            }

            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }

    private fun drawPageNumber(canvas: Canvas, pageNumber: Int, paint: Paint) {
        canvas.drawText("— $pageNumber —", PDF_WIDTH / 2f, PDF_HEIGHT - 28f, paint)
    }

    private fun drawPdfCoverPage(canvas: Canvas, book: DraftBookEntity) {
        val coverBytes = readCoverBytes(book)
        if (coverBytes != null) {
            val bitmap = runCatching { BitmapFactory.decodeByteArray(coverBytes, 0, coverBytes.size) }.getOrNull()
            if (bitmap != null) {
                try {
                    canvas.drawColor(Color.parseColor("#1F1B17"))
                    val srcRect = Rect(0, 0, bitmap.width, bitmap.height)
                    val dstRect = computeCenterCropDst(bitmap.width, bitmap.height, PDF_WIDTH, PDF_HEIGHT)
                    canvas.drawBitmap(bitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
                    return
                } finally {
                    bitmap.recycle()
                }
            }
        }

        // Typographic fallback cover
        canvas.drawColor(Color.parseColor("#2A2220"))
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C7A36B")
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(36f, 36f, PDF_WIDTH - 36f, PDF_HEIGHT - 36f, borderPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5EDE0")
            textSize = 34f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D8C7AE")
            textSize = 15f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C7A36B")
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val textWidth = PDF_WIDTH - 120
        val titleText = book.title.ifBlank { "Adsız Kitap" }
        val titleLayout = StaticLayout.Builder
            .obtain(titleText, 0, titleText.length, titlePaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate(60f, 250f)
        titleLayout.draw(canvas)
        canvas.restore()

        var y = 270f + titleLayout.height
        if (book.subtitle.isNotBlank()) {
            val subLayout = StaticLayout.Builder
                .obtain(book.subtitle, 0, book.subtitle.length, subtitlePaint, textWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .build()
            canvas.save()
            canvas.translate(60f, y)
            subLayout.draw(canvas)
            canvas.restore()
        }

        val authorText = book.author.ifBlank { "Yazar" }
        val authorLayout = StaticLayout.Builder
            .obtain(authorText, 0, authorText.length, authorPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()
        canvas.save()
        canvas.translate(60f, PDF_HEIGHT - 160f)
        authorLayout.draw(canvas)
        canvas.restore()
    }

    private fun computeCenterCropDst(srcW: Int, srcH: Int, dstW: Int, dstH: Int): RectF {
        val scale = max(dstW.toFloat() / srcW.coerceAtLeast(1), dstH.toFloat() / srcH.coerceAtLeast(1))
        val scaledW = srcW * scale
        val scaledH = srcH * scale
        val left = (dstW - scaledW) / 2f
        val top = (dstH - scaledH) / 2f
        return RectF(left, top, left + scaledW, top + scaledH)
    }

    fun exportAsMarkdown(
        book: DraftBookEntity,
        chapters: List<DraftChapterEntity>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# ${book.title}")
        sb.appendLine()
        if (book.subtitle.isNotBlank()) {
            sb.appendLine("*${book.subtitle}*")
            sb.appendLine()
        }
        sb.appendLine("**Yazar:** ${book.author.ifBlank { "Yazar" }}")
        if (book.genre.isNotBlank()) {
            sb.appendLine("**Tür:** ${book.genre}")
        }
        sb.appendLine()
        if (book.synopsis.isNotBlank()) {
            sb.appendLine("> ${book.synopsis}")
            sb.appendLine()
        }
        chapters.sortedBy { it.orderIndex }.forEach { ch ->
            sb.appendLine("## ${ch.title}")
            sb.appendLine()
            if (ch.content.isNotBlank()) {
                sb.appendLine(ch.content.trim())
                sb.appendLine()
            }
        }
        return sb.toString().trimEnd() + "\n"
    }

    fun exportAsHtml(
        book: DraftBookEntity,
        chapters: List<DraftChapterEntity>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html>")
        sb.appendLine("<html lang=\"tr\">")
        sb.appendLine("<head>")
        sb.appendLine("<meta charset=\"UTF-8\">")
        sb.appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        sb.appendLine("<title>${Epub3Builder.escapeXml(book.title)}</title>")
        sb.appendLine(
            """
            <style>
              body { font-family: Georgia, serif; background: #fbf8f3; color: #1f1b17; line-height: 1.75; margin: 0; padding: 28px; }
              main { max-width: 720px; margin: 0 auto; }
              header { border-bottom: 1px solid #d5c8b9; padding-bottom: 20px; margin-bottom: 32px; text-align: center; }
              h1 { margin: 0 0 8px; font-size: 2.2rem; line-height: 1.2; }
              .subtitle { font-style: italic; color: #5b4e43; margin: 0 0 10px; }
              .author { font-family: sans-serif; color: #7d2e17; font-size: 0.95rem; letter-spacing: 0.04em; }
              h2 { margin-top: 42px; font-size: 1.55rem; border-bottom: 1px solid #e3dacd; padding-bottom: 6px; }
              p { margin: 0 0 1em; text-align: justify; }
              blockquote { margin: 18px 0; padding: 12px 16px; border-left: 4px solid #b3472a; background: #f0eae0; font-style: italic; border-radius: 6px; }
              .scene-break { text-align: center; letter-spacing: 0.35em; color: #6b5e52; margin: 24px 0; }
            </style>
            """.trimIndent(),
        )
        sb.appendLine("</head>")
        sb.appendLine("<body><main>")
        sb.appendLine("<header>")
        sb.appendLine("<h1>${Epub3Builder.escapeXml(book.title)}</h1>")
        if (book.subtitle.isNotBlank()) {
            sb.appendLine("<p class=\"subtitle\">${Epub3Builder.escapeXml(book.subtitle)}</p>")
        }
        sb.appendLine("<p class=\"author\">${Epub3Builder.escapeXml(book.author.ifBlank { "Yazar" })}</p>")
        sb.appendLine("</header>")

        chapters.sortedBy { it.orderIndex }.forEach { ch ->
            sb.appendLine("<article>")
            sb.appendLine("<h2>${Epub3Builder.escapeXml(ch.title)}</h2>")
            sb.appendLine(Epub3Builder.convertMarkdownLinesToXhtml(ch.content))
            sb.appendLine("</article>")
        }

        sb.appendLine("</main></body></html>")
        return sb.toString()
    }

    fun exportAsTxt(
        book: DraftBookEntity,
        chapters: List<DraftChapterEntity>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(book.title)
        if (book.subtitle.isNotBlank()) {
            sb.appendLine(book.subtitle)
        }
        sb.appendLine(book.author.ifBlank { "Yazar" })
        sb.appendLine()
        sb.appendLine("=".repeat(40))
        sb.appendLine()

        chapters.sortedBy { it.orderIndex }.forEach { ch ->
            sb.appendLine(ch.title.uppercase())
            sb.appendLine()
            val cleanedLines = ch.content
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .split('\n')
                .map { line ->
                    val t = line.trim()
                    when {
                        t.startsWith("### ") -> t.removePrefix("### ").trim()
                        t.startsWith("## ") -> t.removePrefix("## ").trim()
                        t.startsWith("# ") -> t.removePrefix("# ").trim()
                        t.startsWith("> ") -> "\"${t.removePrefix("> ").trim()}\""
                        else -> line
                    }.let(::stripMarkdownInline)
                }
            sb.appendLine(cleanedLines.joinToString("\n").trim())
            sb.appendLine()
            sb.appendLine()
        }
        return sb.toString().trimEnd() + "\n"
    }

    fun suggestedFileName(title: String, extension: String): String {
        val cleaned = title
            .replace(Regex("[\\\\/:*?\"<>|]"), " ")
            .replace(Regex("\\s+"), "-")
            .trim('-')
            .take(48)
            .ifBlank { "telkit-kitap" }
        return "$cleaned.$extension"
    }

    private fun stripMarkdownInline(text: String): String =
        text
            .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
            .replace(Regex("(?<!\\*)\\*([^*]+?)\\*(?!\\*)"), "$1")
}
