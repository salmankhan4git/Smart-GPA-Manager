package com.salman.gpamanager.domain.assistant

object UndoManager {
    private val undoStack = mutableListOf<UndoToken>()

    fun pushToken(token: UndoToken) {
        undoStack.add(token)
        if (undoStack.size > 10) {
            undoStack.removeAt(0)
        }
    }

    fun popToken(userId: Long): UndoToken? {
        val lastIdx = undoStack.indexOfLast { it.userId == userId }
        if (lastIdx >= 0) {
            return undoStack.removeAt(lastIdx)
        }
        return null
    }

    fun clear() {
        undoStack.clear()
    }
}
