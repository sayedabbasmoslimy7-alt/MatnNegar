package com.matnnegar.app.parser

sealed interface DocumentBlock {
    data class Heading(val level: Int, val text: String, val start: Int, val end: Int) : DocumentBlock
    data class TreeEdge(val parent: String, val child: String, val start: Int, val end: Int) : DocumentBlock
    data class Paragraph(val text: String, val start: Int, val end: Int) : DocumentBlock
    data class Divider(val start: Int, val end: Int) : DocumentBlock
}

object DocumentParser {
    private val edge = Regex("^\\s*(.+?)\\s*-->\\s*(.+?)\\s*$")
    private val heading = Regex("^\\s*(#{1,6})\\s+(.+?)\\s*$")

    fun parse(source: String): List<DocumentBlock> {
        val result = mutableListOf<DocumentBlock>()
        var offset = 0
        source.splitToSequence('\n').forEach { line ->
            val end = offset + line.length
            val trimmed = line.trim()
            when {
                trimmed.matches(Regex("-{3,}")) -> result += DocumentBlock.Divider(offset, end)
                heading.matches(line) -> {
                    val match = heading.matchEntire(line)!!
                    result += DocumentBlock.Heading(match.groupValues[1].length, match.groupValues[2], offset, end)
                }
                edge.matches(line) -> {
                    val match = edge.matchEntire(line)!!
                    result += DocumentBlock.TreeEdge(match.groupValues[1].trim(), match.groupValues[2].trim(), offset, end)
                }
                trimmed.isNotEmpty() -> result += DocumentBlock.Paragraph(line, offset, end)
            }
            offset = end + 1
        }
        return result
    }
}
