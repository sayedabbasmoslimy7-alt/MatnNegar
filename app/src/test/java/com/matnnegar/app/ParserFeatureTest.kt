package com.matnnegar.app

import org.junit.Assert.assertEquals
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

    @Test fun codeBoxesDoNotParseTreeSyntaxInsideCode() {
        val source = "\"\"\"[python]\nA --> B\n\"\"\"\nA --> C"
        val parsed = TextParser.parse(source)
        assertEquals(listOf("A" to "C"), parsed.treeEdges)
        assertTrue(parsed.allBoxes.single().isCode)
    }
}
