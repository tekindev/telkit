package com.tekindev.telkit.domain.reader

import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook

data class IndexedBlock(
    val blockIndex: Int,
    val block: ContentBlock,
)

data class BookPage(
    val pageIndex: Int,
    val chapterIndex: Int,
    val chapterTitle: String,
    val blocks: List<IndexedBlock>,
)

object BookPaginator {
    fun paginate(
        book: ParsedBook,
        fontSizeSp: Float,
        lineHeightMultiplier: Float,
        horizontalMarginDp: Int,
    ): List<BookPage> {
        val budget = calculateCharBudget(fontSizeSp, lineHeightMultiplier, horizontalMarginDp)
        val pages = mutableListOf<BookPage>()

        for (chapter in book.chapters) {
            if (chapter.blocks.isEmpty()) continue
            var currentBlocks = mutableListOf<IndexedBlock>()
            var currentWeight = 0

            chapter.blocks.forEachIndexed { blockIdx, block ->
                val weight = blockWeight(block)
                if (currentBlocks.isNotEmpty() && currentWeight + weight > budget) {
                    pages.add(
                        BookPage(
                            pageIndex = pages.size,
                            chapterIndex = chapter.index,
                            chapterTitle = chapter.title,
                            blocks = currentBlocks,
                        ),
                    )
                    currentBlocks = mutableListOf()
                    currentWeight = 0
                }
                currentBlocks.add(IndexedBlock(blockIndex = blockIdx, block = block))
                currentWeight += weight
            }

            if (currentBlocks.isNotEmpty()) {
                pages.add(
                    BookPage(
                        pageIndex = pages.size,
                        chapterIndex = chapter.index,
                        chapterTitle = chapter.title,
                        blocks = currentBlocks,
                    ),
                )
            }
        }

        if (pages.isEmpty()) {
            pages.add(
                BookPage(
                    pageIndex = 0,
                    chapterIndex = 0,
                    chapterTitle = book.title,
                    blocks = listOf(
                        IndexedBlock(0, ContentBlock.Paragraph("Bu kitapta gösterilecek metin bulunamadı.")),
                    ),
                ),
            )
        }
        return pages
    }

    fun findPageIndex(
        pages: List<BookPage>,
        chapterIndex: Int,
        blockIndex: Int,
    ): Int {
        if (pages.isEmpty()) return 0
        val exact = pages.indexOfFirst { page ->
            page.chapterIndex == chapterIndex &&
                page.blocks.any { it.blockIndex == blockIndex }
        }
        if (exact >= 0) return exact

        val chapterFirst = pages.indexOfFirst { it.chapterIndex == chapterIndex }
        if (chapterFirst >= 0) return chapterFirst

        return pages.indexOfLast { it.chapterIndex < chapterIndex }.coerceAtLeast(0)
    }

    private fun calculateCharBudget(
        fontSizeSp: Float,
        lineHeightMultiplier: Float,
        horizontalMarginDp: Int,
    ): Int {
        val baseDensity = (18f * 1.6f) / (fontSizeSp.coerceAtLeast(10f) * lineHeightMultiplier.coerceAtLeast(1f))
        val marginFactor = (1f - ((horizontalMarginDp - 16) * 0.01f)).coerceIn(0.75f, 1.1f)
        return (1050f * baseDensity * marginFactor).toInt().coerceIn(380, 1800)
    }

    private fun blockWeight(block: ContentBlock): Int = when (block) {
        is ContentBlock.Heading -> block.text.length + 120
        is ContentBlock.Quote -> block.text.length + 90
        is ContentBlock.Paragraph -> block.text.length + 60
    }
}
