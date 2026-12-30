package com.matnnegar.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserFeatureTest {
    @Test fun parsesNestedBoxesAndKeepsTheirSourceRanges() {
        val source = "\"\"\"[outer]\nbefore\n\"\"\"[inner]\ninside\n\"\"\"\nafter\n\"\"\""
        val parsed = TextParser.parse(source)
        assertEquals(1, parsed.boxes.size)
        assertEquals("outer", parsed.boxes.first().title)
        assertEquals(1, parsed.boxes.first().children.size)
        assertEquals("inner", parsed.boxes.first().children.first().title)
        assertEquals(source, source.substring(parsed.boxes.first().startOffset, parsed.boxes.first().endOffset))
    }

    @Test fun incompleteBoxesKeepTheirEntireBodyInPreviewRange() {
        val source = "\"\"\"[draft]\nkeep all characters"
        val box = TextParser.parse(source).boxes.single()
        assertEquals(source.length, box.contentEndOffset)
        assertEquals("\nkeep all characters", source.substring(box.titleEndOffset, box.contentEndOffset))
    }

    @Test fun parsesRelativeColumnWeightsAndAbsoluteCellOffsets() {
        val source = "before\n| <12> Name | <15> Description |\n---\n| Ada | Engineer |\nafter"
        val table = TableParser.parse(source).single()
        assertEquals(listOf(12, 15), table.columnWeights)
        assertEquals("Name", table.header[0].text)
        assertEquals(source.indexOf("Ada"), table.rows.first().cells.first().start)
        assertEquals("Description", table.header[1].text)
    }

    @Test fun treeCyclesRemainVisibleInsteadOfDisappearing() {
        val roots = TextParser.treeRoots(listOf("A" to "B", "B" to "A"))
        assertEquals(1, roots.size)
        assertEquals("A", roots.single().name)
        assertEquals("B", roots.single().children.single().name)
    }

    @Test fun escapedPipesStayInsideTheirTableCell() {
        val cells = TableParser.parseCells("| left\\|right | next |", 20)
        assertEquals(listOf("left|right", "next"), cells.map { it.text })
        assertEquals(22, cells.first().start)
        assertEquals(33, cells.first().end)
        assertEquals(36, cells[1].start)
        assertEquals(40, cells[1].end)
    }

    @Test fun parsesSafeMailtoLinks() {
        val parsed = TextParser.parse("پیوند[تماس](mailto:hello@example.com)")
        assertEquals("mailto:hello@example.com", parsed.links.single().url)
    }

    @Test fun codeBoxesDoNotParseTreeSyntaxInsideCode() {
        val source = "\"\"\"[python]\nA --> B\n\"\"\"\nA --> C"
        val parsed = TextParser.parse(source)
        assertEquals(listOf("A" to "C"), parsed.treeEdges)
        assertTrue(parsed.allBoxes.single().isCode)
    }
    @Test fun findReplaceSupportsLiteralCaseInsensitiveSearch() {
        val pattern = FindReplaceEngine.compile("kotlin", false, false, false)!!
        assertEquals("I use Java and Kotlin", FindReplaceEngine.replaceAll("I use Java and kotlin", pattern, "Kotlin"))
    }

    @Test fun findReplaceSupportsRegexAndUnicodeWholeWords() {
        val pattern = FindReplaceEngine.compile("کتاب", false, true, false)!!
        assertEquals(1, pattern.findAll("این کتاب خوب است؛ کتابخانه بزرگ است.").count())
        val digits = FindReplaceEngine.compile("[0-9]+", true, false, true)!!
        assertEquals("نسخه X", FindReplaceEngine.replaceAll("نسخه 12", digits, "X"))
    }

    @Test fun invalidRegularExpressionsAreRejectedSafely() {
        assertEquals(null, FindReplaceEngine.compile("(", true, false, false))
    }

    @Test fun selectionEngineSelectsPersianWordsAndCurrentLine() {
        val source = "سلام دنیا\nHello world"
        val word = SelectionEngine.selectWord(source, 2)
        assertEquals("سلام", source.substring(word.min, word.max))
        val line = SelectionEngine.selectLine(source, 8)
        assertEquals("سلام دنیا", source.substring(line.min, line.max))
    }

    @Test fun selectionEngineExpandsAndContractsInMultipleSteps() {
        val source = "one two three"
        val first = SelectionEngine.selectWord(source, 1)
        val expanded = SelectionEngine.expand(source, first)
        assertEquals("one two", source.substring(expanded.min, expanded.max))
        val contracted = SelectionEngine.contract(source, expanded)
        assertEquals("one", source.substring(contracted.min, contracted.max))
    }

    @Test fun globalSearchSupportsAndOrAndRegexWithSourceOffsets() {
        val docs = listOf(
            com.matnnegar.app.data.DocumentEntity("1", "زیست", "سلول و ژنتیک", 1L),
            com.matnnegar.app.data.DocumentEntity("2", "برنامه", "Kotlin Compose", 2L),
            com.matnnegar.app.data.DocumentEntity("3", "یادداشت", "سلول گیاهی", 3L)
        )
        val andHits = DocumentSearchEngine.search(docs, "سلول ژنتیک")
        assertEquals(listOf("1"), andHits.map { it.documentId })
        val orHits = DocumentSearchEngine.search(docs, "ژنتیک OR Compose")
        assertEquals(setOf("1", "2"), orHits.map { it.documentId }.toSet())
        val regexHits = DocumentSearchEngine.search(docs, "سلول\\s+[\\p{L}]+", true)
        assertEquals(setOf("1", "3"), regexHits.map { it.documentId }.toSet())
        assertEquals(0, andHits.single().offset)
        assertEquals("سلول", andHits.single().query)
    }

    @Test fun editorTransformationKeepsSourceOffsetsAcrossMixedDirectionsAndLineNumbers() {
        val source = "سلام English\nA --> B"
        val transformed = SyntaxLtrTransformation(emptyList(), showLineNumbers = true)
            .filter(androidx.compose.ui.text.AnnotatedString(source))
        for (offset in 0..source.length) {
            val mapped = transformed.offsetMapping.originalToTransformed(offset)
            assertEquals(offset, transformed.offsetMapping.transformedToOriginal(mapped))
        }
        assertTrue(transformed.text.text.contains("1"))
        assertTrue(transformed.text.text.contains("2"))
    }

    @Test fun diffEngineMarksAddedRemovedAndUnchangedLines() {
        val diff = DiffEngine.diff("one\ntwo\nthree", "one\nTWO\nthree\nfour")
        assertEquals(listOf("  one", "- two", "+ TWO", "  three", "+ four"), diff)
    }

    @Test fun diffEngineBoundsLargeComparisons() {
        val old = (1..1500).joinToString("\n") { "line $it" }
        val newer = (1..1500).joinToString("\n") { "changed $it" }
        assertTrue(DiffEngine.diff(old, newer, maxCells = 100).last().contains("محدود شد"))
    }

    @Test fun previewFilterMatchesSourceRangesWithoutChangingSource() {
        val source = "عنوان\\nمتن فارسی و English"
        assertTrue(PreviewFilterEngine.matches(source, 6, source.length, "ENGLISH"))
        assertFalse(PreviewFilterEngine.matches(source, 0, 5, "English"))
        assertTrue(PreviewFilterEngine.matches(source, 0, 5, ""))
        assertEquals("عنوان\\nمتن فارسی و English", source)
    }

}
