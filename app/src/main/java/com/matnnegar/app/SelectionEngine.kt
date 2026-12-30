package com.matnnegar.app

import androidx.compose.ui.text.TextRange

object SelectionEngine {
    private fun isWordCharacter(char: Char): Boolean =
        char.isLetterOrDigit() || char == '_'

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
        val start = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0))
            .let { if (it < 0) 0 else it + 1 }
        val nextBreak = text.indexOf('\n', cursor)
        val end = if (nextBreak < 0) text.length else nextBreak
        return TextRange(start, end)
    }

    fun expand(text: String, selection: TextRange): TextRange {
        val start = minOf(selection.start, selection.end).coerceIn(0, text.length)
        val end = maxOf(selection.start, selection.end).coerceIn(start, text.length)
        if (start == end) return selectWord(text, start)
        val left = if (start > 0) selectWord(text, start - 1).start else start
        val right = if (end < text.length) selectWord(text, end).end else end
        return TextRange(minOf(left, start), maxOf(right, end))
    }

    fun contract(text: String, selection: TextRange): TextRange {
        val start = minOf(selection.start, selection.end).coerceIn(0, text.length)
        val end = maxOf(selection.start, selection.end).coerceIn(start, text.length)
        if (start == end) return selection
        val innerStart = selectWord(text, start).let { if (it.start == start) it.end else start }
        val innerEnd = selectWord(text, (end - 1).coerceAtLeast(0)).let { if (it.end == end) it.start else end }
        return if (innerStart <= innerEnd) TextRange(innerStart, innerEnd) else TextRange(start)
    }
}
