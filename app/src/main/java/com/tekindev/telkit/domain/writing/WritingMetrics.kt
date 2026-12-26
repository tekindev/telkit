package com.tekindev.telkit.domain.writing

data class TextStats(
    val words: Int,
    val characters: Int,
    val charactersNoSpaces: Int,
    val paragraphs: Int,
    val estimatedReadMinutes: Int,
)

object WritingMetrics {
    private val whitespaceRegex = Regex("\\s+")
    private val wordCharRegex = Regex("[\\p{L}\\p{N}]")

    fun analyze(text: String): TextStats {
        if (text.isBlank()) {
            return TextStats(
                words = 0,
                characters = text.length,
                charactersNoSpaces = text.count { !it.isWhitespace() },
                paragraphs = 0,
                estimatedReadMinutes = 0,
            )
        }

        val words = text
            .trim()
            .split(whitespaceRegex)
            .count { token -> token.isNotEmpty() && wordCharRegex.containsMatchIn(token) }

        val paragraphs = text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .count { line ->
                val trimmed = line.trim()
                trimmed.isNotEmpty() && trimmed != "* * *" && trimmed != "---"
            }

        val charactersNoSpaces = text.count { !it.isWhitespace() }
        val readMinutes = if (words == 0) 0 else ((words + 199) / 200).coerceAtLeast(1)

        return TextStats(
            words = words,
            characters = text.length,
            charactersNoSpaces = charactersNoSpaces,
            paragraphs = paragraphs,
            estimatedReadMinutes = readMinutes,
        )
    }

    fun formatCompact(stats: TextStats): String {
        val readLabel = if (stats.estimatedReadMinutes <= 0) {
            "0 dk"
        } else {
            "~${stats.estimatedReadMinutes} dk"
        }
        return "${stats.words} kelime • ${stats.characters} karakter • $readLabel"
    }
}
