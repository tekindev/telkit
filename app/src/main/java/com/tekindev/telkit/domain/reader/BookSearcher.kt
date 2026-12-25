package com.tekindev.telkit.domain.reader

import com.tekindev.telkit.domain.model.ContentBlock
import com.tekindev.telkit.domain.model.ParsedBook
import java.util.Locale

data class SearchMatch(
    val chapterIndex: Int,
    val blockIndex: Int,
    val chapterTitle: String,
    val snippet: String,
    val matchStartInSnippet: Int,
    val matchLength: Int,
)

object BookSearcher {
    private val TURKISH_LOCALE = Locale("tr", "TR")

    fun search(
        book: ParsedBook,
        query: String,
        maxResults: Int = 100,
    ): List<SearchMatch> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()

        val needle = trimmed.lowercase(TURKISH_LOCALE)
        val results = mutableListOf<SearchMatch>()

        for (chapter in book.chapters) {
            chapter.blocks.forEachIndexed { blockIdx, block ->
                if (results.size >= maxResults) return results
                val text = when (block) {
                    is ContentBlock.Heading -> block.text
                    is ContentBlock.Paragraph -> block.text
                    is ContentBlock.Quote -> block.text
                }
                val haystack = text.lowercase(TURKISH_LOCALE)
                var searchFrom = 0
                while (results.size < maxResults) {
                    val foundAt = haystack.indexOf(needle, startIndex = searchFrom)
                    if (foundAt < 0) break

                    val snippetStart = (foundAt - 36).coerceAtLeast(0)
                    val snippetEnd = (foundAt + needle.length + 60).coerceAtMost(text.length)
                    val prefix = if (snippetStart > 0) "…" else ""
                    val suffix = if (snippetEnd < text.length) "…" else ""
                    val snippet = prefix + text.substring(snippetStart, snippetEnd) + suffix
                    val matchStart = prefix.length + (foundAt - snippetStart)

                    results.add(
                        SearchMatch(
                            chapterIndex = chapter.index,
                            blockIndex = blockIdx,
                            chapterTitle = chapter.title,
                            snippet = snippet,
                            matchStartInSnippet = matchStart.coerceIn(0, snippet.length),
                            matchLength = needle.length.coerceAtMost(
                                (snippet.length - matchStart).coerceAtLeast(0),
                            ),
                        ),
                    )
                    searchFrom = foundAt + needle.length
                }
            }
        }
        return results
    }
}
