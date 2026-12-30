package com.emilioeh.cudo.model

/** Undo and redo for a board's items: each step keeps the whole item list as it was. */
class History(private val limit: Int = 200) {
    private val undo = ArrayDeque<List<Item>>()
    private val redo = ArrayDeque<List<Item>>()

    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()

    /** Call with the items as they were just before a change. */
    fun record(before: List<Item>) {
        undo.addLast(before)
        if (undo.size > limit) undo.removeFirst()
        redo.clear()
    }

    /** Drops the newest step, for a change that is about to be replaced by another take on it. */
    fun forget() {
        undo.removeLastOrNull()
    }

    /** Changes every kept step the same way, so a quiet change like a helper's name survives undo and redo. */
    fun patch(block: (List<Item>) -> List<Item>) {
        for (i in undo.indices) undo[i] = block(undo[i])
        for (i in redo.indices) redo[i] = block(redo[i])
    }

    fun undo(current: List<Item>): List<Item>? {
        val prev = undo.removeLastOrNull() ?: return null
        redo.addLast(current)
        return prev
    }

    fun redo(current: List<Item>): List<Item>? {
        val next = redo.removeLastOrNull() ?: return null
        undo.addLast(current)
        return next
    }
}
