package com.matnnegar.app

import androidx.compose.ui.text.TextRange

object SelectionEngine {
    private fun isWordCharacter(char: Char): Boolean {
        val type = Character.getType(char)
        return char.isLetterOrDigit() ||
            char == '_' ||
            char == '\u200C' ||
            char == '\u200D' ||
            type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt()
    }

    fun selectWord(text: String, offset: Int): TextRange {
        if (text.isEmpty()) return TextRange(0)
        var cursor = offset.coerceIn(0, text.length)
        if (cursor == text.length || !isWordCharacter(text[cursor])) {
            if (cursor > 0 && isWordCharacter(text[cursor - 1])) cursor--
            else return TextRange(cursor)
        }
        var start = cursor
        var end = cursor
        while (start > 0 && isWordCharacter(text[start - 1])) start--
        while (end < text.length && isWordCharacter(text[end])) end++
        return TextRange(start, end)
    }

    fun selectLine(text: String, offset: Int): TextRange {
        val cursor = offset.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', cursor - 1)
            .let { if (it < 0) 0 else it + 1 }
        val nextBreak = text.indexOf('\n', cursor)
        val end = if (nextBreak < 0) text.length else nextBreak
        return TextRange(start, end)
    }

    fun expand(text: String, selection: TextRange): TextRange {
        val start = minOf(selection.start, selection.end).coerceIn(0, text.length)
        val end = maxOf(selection.start, selection.end).coerceIn(start, text.length)
        if (start == end) return selectWord(text, start)

        var leftCursor = start - 1
        while (leftCursor >= 0 && !isWordCharacter(text[leftCursor])) leftCursor--
        val left = if (leftCursor >= 0) selectWord(text, leftCursor).start else start

        var rightCursor = end
        while (rightCursor < text.length && !isWordCharacter(text[rightCursor])) rightCursor++
        val right = if (rightCursor < text.length) selectWord(text, rightCursor).end else end
        return TextRange(left, right)
    }

    fun contract(text: String, selection: TextRange): TextRange {
        val start = minOf(selection.start, selection.end).coerceIn(0, text.length)
        val end = maxOf(selection.start, selection.end).coerceIn(start, text.length)
        if (start == end) return selection

        val lastWord = selectWord(text, (end - 1).coerceAtLeast(0))
        if (lastWord.start > start) {
            var newEnd = lastWord.start
            while (newEnd > start && text[newEnd - 1].isWhitespace()) newEnd--
            return TextRange(start, newEnd)
        }
        val firstWord = selectWord(text, start)
        if (firstWord.end < end) {
            var newStart = firstWord.end
            while (newStart < end && text[newStart].isWhitespace()) newStart++
            return TextRange(newStart, end)
        }
        return TextRange(start)
    }
}
