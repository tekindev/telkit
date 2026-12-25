package com.tekindev.telkit.domain.export

import com.tekindev.telkit.data.local.AnnotationEntity
import com.tekindev.telkit.data.local.BookmarkEntity
import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.HighlightColor
import com.tekindev.telkit.domain.model.ParsedBook

object AnnotatedBookExporter {
    fun exportAsHtml(
        book: ParsedBook,
        annotations: List<AnnotationEntity>,
        bookmarks: List<BookmarkEntity>,
    ): String {
        val annotationMap = annotations.groupBy { it.chapterIndex to it.blockIndex }
        val bookmarkSet = bookmarks.map { it.chapterIndex to it.blockIndex }.toSet()

        val sb = StringBuilder()
        sb.appendLine("<!DOCTYPE html>")
        sb.appendLine("<html lang=\"tr\">")
        sb.appendLine("<head>")
        sb.appendLine("<meta charset=\"UTF-8\">")
        sb.appendLine("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
        sb.appendLine("<title>${escapeHtml(book.title)}</title>")
        sb.appendLine(
            """
            <style>
              body { font-family: Georgia, serif; background: #fbf8f3; color: #1f1b17; line-height: 1.75; margin: 0; padding: 24px; }
              main { max-width: 740px; margin: 0 auto; }
              header { border-bottom: 1px solid #d5c8b9; padding-bottom: 18px; margin-bottom: 28px; }
              h1 { margin: 0 0 6px; font-size: 2rem; line-height: 1.25; }
              .meta { color: #52473d; font-family: sans-serif; font-size: 0.95rem; }
              h2 { margin-top: 38px; font-size: 1.45rem; border-bottom: 1px solid #e3dacd; padding-bottom: 6px; }
              h3 { margin-top: 24px; font-size: 1.2rem; }
              blockquote { margin: 16px 0; padding: 12px 16px; border-left: 4px solid #b3472a; background: #f0eae0; font-style: italic; border-radius: 6px; }
              .annotated { padding: 10px 14px; border-left: 4px solid #d49b00; border-radius: 6px; margin: 14px 0; }
              .note { margin: 8px 0 18px 14px; padding: 10px 14px; background: #fff; border: 1px solid #d5c8b9; border-radius: 8px; font-family: sans-serif; font-size: 0.92rem; color: #3a322a; }
              .bookmark { display: inline-block; font-family: sans-serif; font-size: 0.78rem; background: #fce4da; color: #7d2e17; padding: 2px 8px; border-radius: 999px; margin-bottom: 6px; }
              section.summary { background: #f0eae0; padding: 14px 18px; border-radius: 12px; margin-bottom: 28px; font-family: sans-serif; }
            </style>
            """.trimIndent(),
        )
        sb.appendLine("</head>")
        sb.appendLine("<body><main>")

        sb.appendLine("<header>")
        sb.appendLine("<h1>${escapeHtml(book.title)}</h1>")
        sb.appendLine(
            "<p class=\"meta\">${escapeHtml(book.author)} • ${annotations.size} vurgu/not • ${bookmarks.size} yer imi • Telkit ile dışa aktarıldı</p>",
        )
        sb.appendLine("</header>")

        if (bookmarks.isNotEmpty()) {
            sb.appendLine("<section class=\"summary\"><strong>Yer İmleri</strong><ul>")
            bookmarks.forEach { bm ->
                sb.appendLine("<li>${escapeHtml(bm.label)}</li>")
            }
            sb.appendLine("</ul></section>")
        }

        for (chapter in book.chapters) {
            sb.appendLine("<article>")
            sb.appendLine("<h2>${escapeHtml(chapter.title)}</h2>")
            chapter.blocks.forEachIndexed { blockIdx, block ->
                val key = chapter.index to blockIdx
                val hasBookmark = key in bookmarkSet
                val blockAnnotations = annotationMap[key].orEmpty()

                if (hasBookmark) {
                    sb.appendLine("<span class=\"bookmark\">Yer İmi</span>")
                }

                when (block) {
                    is ContentBlock.Heading -> {
                        val tag = if (block.level <= 2) "h3" else "h4"
                        sb.appendLine("<$tag>${escapeHtml(block.text)}</$tag>")
                    }
                    is ContentBlock.Quote -> {
                        if (blockAnnotations.isNotEmpty()) {
                            val color = HighlightColor.fromName(blockAnnotations.first().highlightColor)
                            sb.appendLine(
                                "<blockquote style=\"background:${color.cssBg};border-left-color:${color.cssBorder};\">${escapeHtml(block.text)}</blockquote>",
                            )
                        } else {
                            sb.appendLine("<blockquote>${escapeHtml(block.text)}</blockquote>")
                        }
                    }
                    is ContentBlock.Paragraph -> {
                        if (blockAnnotations.isNotEmpty()) {
                            val color = HighlightColor.fromName(blockAnnotations.first().highlightColor)
                            sb.appendLine(
                                "<p class=\"annotated\" style=\"background:${color.cssBg};border-left-color:${color.cssBorder};\">${escapeHtml(block.text)}</p>",
                            )
                        } else {
                            sb.appendLine("<p>${escapeHtml(block.text)}</p>")
                        }
                    }
                }

                blockAnnotations.filter { it.noteText.isNotBlank() }.forEach { note ->
                    val color = HighlightColor.fromName(note.highlightColor)
                    sb.appendLine(
                        "<aside class=\"note\"><strong>Not (${escapeHtml(color.displayName)}):</strong> ${escapeHtml(note.noteText)}</aside>",
                    )
                }
            }
            sb.appendLine("</article>")
        }

        sb.appendLine("</main></body></html>")
        return sb.toString()
    }

    fun exportAsMarkdown(
        book: ParsedBook,
        annotations: List<AnnotationEntity>,
        bookmarks: List<BookmarkEntity>,
    ): String {
        val annotationMap = annotations.groupBy { it.chapterIndex to it.blockIndex }
        val bookmarkSet = bookmarks.map { it.chapterIndex to it.blockIndex }.toSet()

        val sb = StringBuilder()
        sb.appendLine("# ${book.title}")
        sb.appendLine()
        sb.appendLine("*${book.author}* — ${annotations.size} vurgu/not, ${bookmarks.size} yer imi")
        sb.appendLine()

        if (bookmarks.isNotEmpty()) {
            sb.appendLine("## Yer İmleri")
            bookmarks.forEach { bm ->
                sb.appendLine("- ${bm.label}")
            }
            sb.appendLine()
        }

        for (chapter in book.chapters) {
            sb.appendLine("## ${chapter.title}")
            sb.appendLine()
            chapter.blocks.forEachIndexed { blockIdx, block ->
                val key = chapter.index to blockIdx
                val hasBookmark = key in bookmarkSet
                val blockAnnotations = annotationMap[key].orEmpty()

                if (hasBookmark) {
                    sb.appendLine("*(Yer İmi)*")
                    sb.appendLine()
                }

                when (block) {
                    is ContentBlock.Heading -> {
                        val hashes = "#".repeat((block.level + 1).coerceIn(3, 6))
                        sb.appendLine("$hashes ${block.text}")
                    }
                    is ContentBlock.Quote -> {
                        sb.appendLine("> ${block.text}")
                    }
                    is ContentBlock.Paragraph -> {
                        if (blockAnnotations.isNotEmpty()) {
                            sb.appendLine("==${block.text}==")
                        } else {
                            sb.appendLine(block.text)
                        }
                    }
                }
                sb.appendLine()

                blockAnnotations.filter { it.noteText.isNotBlank() }.forEach { note ->
                    val color = HighlightColor.fromName(note.highlightColor)
                    sb.appendLine("> **Not (${color.displayName}):** ${note.noteText}")
                    sb.appendLine()
                }
            }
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
        return "$cleaned-notlu.$extension"
    }

    private fun escapeHtml(input: String): String =
        input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
}
