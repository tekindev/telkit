package com.tekindev.telkit.domain.reader

import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import kotlin.math.ceil

object ReadingTimeEstimator {
    const val DEFAULT_WORDS_PER_MINUTE = 200
    private val WORD_SPLIT_REGEX = Regex("\\s+")

    fun countWords(blocks: List<ContentBlock>): Int =
        blocks.sumOf { countWordsInBlock(it) }

    fun countWordsInBlock(block: ContentBlock): Int {
        val text = when (block) {
            is ContentBlock.Heading -> block.text
            is ContentBlock.Paragraph -> block.text
            is ContentBlock.Quote -> block.text
        }.trim()
        if (text.isEmpty()) return 0
        return text.split(WORD_SPLIT_REGEX).count { it.isNotBlank() }
    }

    fun estimateMinutes(
        wordCount: Int,
        wordsPerMinute: Int = DEFAULT_WORDS_PER_MINUTE,
    ): Int {
        if (wordCount <= 0) return 0
        val safeWpm = wordsPerMinute.coerceAtLeast(60)
        return ceil(wordCount.toDouble() / safeWpm.toDouble()).toInt().coerceAtLeast(1)
    }

    fun estimateChapterRemainingMinutes(
        book: ParsedBook,
        chapterIndex: Int,
        blockIndex: Int,
        wordsPerMinute: Int = DEFAULT_WORDS_PER_MINUTE,
    ): Int {
        val chapter = book.chapters.getOrNull(chapterIndex) ?: return 0
        val safeBlock = blockIndex.coerceIn(0, chapter.blocks.size)
        val remainingBlocks = chapter.blocks.drop(safeBlock)
        return estimateMinutes(countWords(remainingBlocks), wordsPerMinute)
    }

    fun estimateBookRemainingMinutes(
        book: ParsedBook,
        chapterIndex: Int,
        blockIndex: Int,
        wordsPerMinute: Int = DEFAULT_WORDS_PER_MINUTE,
    ): Int {
        var totalWords = 0
        for (chapter in book.chapters) {
            when {
                chapter.index < chapterIndex -> Unit
                chapter.index == chapterIndex -> {
                    val safeBlock = blockIndex.coerceIn(0, chapter.blocks.size)
                    totalWords += countWords(chapter.blocks.drop(safeBlock))
                }
                else -> totalWords += countWords(chapter.blocks)
            }
        }
        return estimateMinutes(totalWords, wordsPerMinute)
    }

    fun formatDurationTurkish(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "< 1 dk"
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours == 0 -> "~$minutes dk"
            minutes == 0 -> "~$hours sa"
            else -> "~$hours sa $minutes dk"
        }
    }
}
