package com.matnnegar.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserFeatureTest {
    @Test fun parsesNestedBoxesAndKeepsTheirSourceRanges() {
        val source = """\"\"\"[outer]
before
\"\"\"[inner]
inside
\"\"\"
after
\"\"\""""
        val parsed = TextParser.parse(source)
        assertEquals(1, parsed.boxes.size)
        assertEquals("outer", parsed.boxes.first().title)
        assertEquals(1, parsed.boxes.first().children.size)
        assertEquals("inner", parsed.boxes.first().children.first().title)
        assertEquals(source, source.substring(parsed.boxes.first().startOffset, parsed.boxes.first().endOffset))
    }

    @Test fun parsesRelativeColumnWeightsAndAbsoluteCellOffsets() {
        val source = "before\\n| <12> Name | <15> Description |\\n---\\n| Ada | Engineer |\\nafter"
        val table = TableParser.parse(source).single()
        assertEquals(listOf(12, 15), table.columnWeights)
        assertEquals("Name", table.header[0].text)
        assertEquals(source.indexOf("Ada"), table.rows.first().cells.first().start)
        assertEquals("Description", table.header[1].text)
    }

    @Test fun codeBoxesDoNotParseTreeSyntaxInsideCode() {
        val source = "\"\"\"[python]\\nA --> B\\n\"\"\"\\nA --> C"
        val parsed = TextParser.parse(source)
        assertEquals(listOf("A" to "C"), parsed.treeEdges)
        assertTrue(parsed.allBoxes.single().isCode)
    }
}
