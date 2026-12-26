package com.tekindev.telkit.domain.writing

data class TextEditResult(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int,
)

object MarkdownTextFormatter {

    fun toggleBold(text: String, selStart: Int, selEnd: Int): TextEditResult =
        toggleInlineWrapper(text, selStart, selEnd, marker = "**")

    fun toggleItalic(text: String, selStart: Int, selEnd: Int): TextEditResult =
        toggleInlineWrapper(text, selStart, selEnd, marker = "*")

    fun wrapTurkishQuotes(text: String, selStart: Int, selEnd: Int): TextEditResult {
        val (start, end) = normalizedBounds(text, selStart, selEnd)
        val selected = text.substring(start, end)
        val open = "“"
        val close = "”"
        return if (selected.length >= 2 && selected.startsWith(open) && selected.endsWith(close)) {
            val inner = selected.substring(1, selected.length - 1)
            val updated = text.replaceRange(start, end, inner)
            TextEditResult(updated, start, start + inner.length)
        } else if (start >= 1 && end + 1 <= text.length &&
            text.substring(start - 1, start) == open &&
            text.substring(end, end + 1) == close
        ) {
            val updated = text.substring(0, start - 1) + selected + text.substring(end + 1)
            TextEditResult(updated, start - 1, end - 1)
        } else {
            val wrapped = "$open$selected$close"
            val updated = text.replaceRange(start, end, wrapped)
            if (selected.isEmpty()) {
                TextEditResult(updated, start + 1, start + 1)
            } else {
                TextEditResult(updated, start + 1, start + 1 + selected.length)
            }
        }
    }

    fun toggleHeading(text: String, selStart: Int, selEnd: Int): TextEditResult =
        toggleLinePrefix(text, selStart, selEnd, prefix = "## ")

    fun toggleQuote(text: String, selStart: Int, selEnd: Int): TextEditResult =
        toggleLinePrefix(text, selStart, selEnd, prefix = "> ")

    fun insertDialogueDash(text: String, selStart: Int, selEnd: Int): TextEditResult {
        val (start, end) = normalizedBounds(text, selStart, selEnd)
        val dash = "— "
        val before = text.substring(0, start)
        val after = text.substring(end)
        val insert = if (before.isEmpty() || before.endsWith('\n') || before.endsWith(' ')) {
            dash
        } else {
            "\n$dash"
        }
        val updated = before + insert + after
        val cursor = before.length + insert.length
        return TextEditResult(updated, cursor, cursor)
    }

    fun insertSceneBreak(text: String, selStart: Int, selEnd: Int): TextEditResult {
        val (start, end) = normalizedBounds(text, selStart, selEnd)
        val before = text.substring(0, start)
        val after = text.substring(end)
        val prefix = when {
            before.isEmpty() -> ""
            before.endsWith("\n\n") -> ""
            before.endsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val suffix = when {
            after.startsWith("\n\n") -> ""
            after.startsWith("\n") -> "\n"
            else -> "\n\n"
        }
        val token = "${prefix}* * *${suffix}"
        val updated = before + token + after
        val cursor = before.length + token.length
        return TextEditResult(updated, cursor, cursor)
    }

    private fun toggleInlineWrapper(
        text: String,
        selStart: Int,
        selEnd: Int,
        marker: String,
    ): TextEditResult {
        val (start, end) = normalizedBounds(text, selStart, selEnd)
        val selected = text.substring(start, end)
        val mLen = marker.length

        return if (selected.length >= mLen * 2 &&
            selected.startsWith(marker) &&
            selected.endsWith(marker)
        ) {
            val inner = selected.substring(mLen, selected.length - mLen)
            val updated = text.replaceRange(start, end, inner)
            TextEditResult(updated, start, start + inner.length)
        } else if (start >= mLen && end + mLen <= text.length &&
            text.substring(start - mLen, start) == marker &&
            text.substring(end, end + mLen) == marker
        ) {
            val updated = text.substring(0, start - mLen) + selected + text.substring(end + mLen)
            TextEditResult(updated, start - mLen, end - mLen)
        } else {
            val wrapped = "$marker$selected$marker"
            val updated = text.replaceRange(start, end, wrapped)
            if (selected.isEmpty()) {
                val cursor = start + mLen
                TextEditResult(updated, cursor, cursor)
            } else {
                TextEditResult(updated, start + mLen, start + mLen + selected.length)
            }
        }
    }

    private fun toggleLinePrefix(
        text: String,
        selStart: Int,
        selEnd: Int,
        prefix: String,
    ): TextEditResult {
        val (start, end) = normalizedBounds(text, selStart, selEnd)
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0))
            .let { if (it == -1 || start == 0) 0 else it + 1 }
        return if (text.startsWith(prefix, startIndex = lineStart)) {
            val updated = text.removeRange(lineStart, lineStart + prefix.length)
            val newStart = (start - prefix.length).coerceAtLeast(lineStart)
            val newEnd = (end - prefix.length).coerceAtLeast(newStart)
            TextEditResult(updated, newStart, newEnd)
        } else {
            val updated = text.substring(0, lineStart) + prefix + text.substring(lineStart)
            val newStart = start + prefix.length
            val newEnd = end + prefix.length
            TextEditResult(updated, newStart, newEnd)
        }
    }

    private fun normalizedBounds(text: String, selStart: Int, selEnd: Int): Pair<Int, Int> {
        val max = text.length
        val a = selStart.coerceIn(0, max)
        val b = selEnd.coerceIn(0, max)
        return minOf(a, b) to maxOf(a, b)
    }
}
