package com.matnnegar.app.parser

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentParserTest {
    @Test fun parsesHeadingsAndEdgesWithoutLosingOffsets() {
        val source = "# Title\nA --> B\nBody"
        val result = DocumentParser.parse(source)
        assertEquals(3, result.size)
        assertEquals(0, (result[0] as DocumentBlock.Heading).start)
        assertEquals("A", (result[1] as DocumentBlock.TreeEdge).parent)
        assertEquals("Body", (result[2] as DocumentBlock.Paragraph).text)
    }

    @Test fun blankLinesDoNotBecomeRenderedBlocks() {
        assertEquals(2, DocumentParser.parse("one\n\ntwo").size)
    }
}
