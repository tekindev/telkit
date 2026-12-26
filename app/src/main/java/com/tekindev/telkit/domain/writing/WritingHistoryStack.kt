package com.tekindev.telkit.domain.writing

class WritingHistoryStack(
    initialText: String,
    private val maxSteps: Int = 50,
) {
    private val history = ArrayDeque<String>()
    private var cursor: Int = 0

    init {
        history.addLast(initialText)
    }

    val current: String
        get() = history[cursor]

    val canUndo: Boolean
        get() = cursor > 0

    val canRedo: Boolean
        get() = cursor < history.lastIndex

    fun push(newText: String) {
        if (history[cursor] == newText) return
        while (history.lastIndex > cursor) {
            history.removeLast()
        }
        history.addLast(newText)
        val safeMax = maxSteps.coerceAtLeast(2)
        while (history.size > safeMax) {
            history.removeFirst()
        }
        cursor = history.lastIndex
    }

    fun undo(): String? {
        if (!canUndo) return null
        cursor--
        return history[cursor]
    }

    fun redo(): String? {
        if (!canRedo) return null
        cursor++
        return history[cursor]
    }
}
