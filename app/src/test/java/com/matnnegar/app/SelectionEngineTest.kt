package com.matnnegar.app

import androidx.compose.ui.text.TextRange
import org.junit.Assert.assertEquals
import org.junit.Test

class SelectionEngineTest {
    @Test
    fun selectsPersianWordAtCursor() {
        assertEquals(TextRange(0, 4), SelectionEngine.selectWord("سلام دنیا", 2))
    }

    @Test
    fun selectsEnglishWordAtCursor() {
        assertEquals(TextRange(6, 11), SelectionEngine.selectWord("hello world", 8))
    }

    @Test
    fun keepsPersianHalfSpaceInsideTheSelectedWord() {
        assertEquals(TextRange(0, 6), SelectionEngine.selectWord("می‌روم", 4))
    }

    @Test
    fun selectsWholeLineWithoutNewline() {
        assertEquals(TextRange(4, 7), SelectionEngine.selectLine("one\ntwo\nthree", 6))
    }
}
