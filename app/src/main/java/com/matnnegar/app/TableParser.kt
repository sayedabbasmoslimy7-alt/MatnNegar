package com.matnnegar.app

object TableParser {

    private val DIVIDER = Regex("-{3,}")

    fun isTableRow(line: String): Boolean {
        val t = line.trim()
        if (t.length < 3) return false
        if (!t.startsWith("|") || !t.endsWith("|")) return false
        return t.count { it == '|' } >= 2
    }

    fun isDivider(line: String): Boolean = DIVIDER.matches(line.trim())

    fun parseCells(line: String, lineStart: Int): List<ParsedTableCell> {
        val cells = mutableListOf<ParsedTableCell>()
        val sb = StringBuilder()
        val charStarts = mutableListOf<Int>()
        val charEnds = mutableListOf<Int>()
        var pos = line.indexOf('|') + 1

        fun finishCell(rawEnd: Int) {
            cells.add(createCell(sb.toString(), charStarts, charEnds, rawEnd, lineStart))
            sb.clear()
            charStarts.clear()
            charEnds.clear()
        }

        while (pos < line.length - 1) {
            val c = line[pos]
            if (c == '\\' && pos + 1 < line.length - 1 && line[pos + 1] == '|') {
                sb.append('|')
                charStarts.add(pos)
                charEnds.add(pos + 2)
                pos += 2
                continue
            }
            if (c == '|') {
                finishCell(pos)
                pos++
                continue
            }
            sb.append(c)
            charStarts.add(pos)
            charEnds.add(pos + 1)
            pos++
        }
        finishCell(line.length - 1)
        return cells
    }

    private fun createCell(
        text: String,
        charStarts: List<Int>,
        charEnds: List<Int>,
        rawEnd: Int,
        lineStart: Int
    ): ParsedTableCell {
        val leading = text.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) text.length else it }
        val trailing = text.indexOfLast { !it.isWhitespace() } + 1
        val hasContent = leading < trailing
        val start = if (hasContent) charStarts[leading] else rawEnd
        val end = if (hasContent) charEnds[trailing - 1] else rawEnd
        return ParsedTableCell(text.trim(), lineStart + start, lineStart + end)
    }

    fun parse(source: String): List<ParsedTable> {
        val lines = source.split("\n")
        val lineStarts = IntArray(lines.size)
        var acc = 0
        for (i in lines.indices) {
            lineStarts[i] = acc
            acc += lines[i].length + 1
        }

        val result = mutableListOf<ParsedTable>()
        var i = 0
        while (i < lines.size) {
            if (!isTableRow(lines[i])) { i++; continue }
            val headerLineIdx = i
            var j = i + 1
            if (j >= lines.size || !isDivider(lines[j])) { i++; continue }
            val bodyStart = j + 1
            var k = bodyStart
            val bodyRows = mutableListOf<ParsedTableRow>()
            while (k < lines.size) {
                if (isTableRow(lines[k])) {
                    val cells = parseCells(lines[k], lineStarts[k])
                    bodyRows.add(ParsedTableRow(cells, lineStarts[k], lineStarts[k] + lines[k].length))
                    k++
                } else if (lines[k].isBlank() && (k + 1) < lines.size && isTableRow(lines[k + 1])) {
                    k++
                } else {
                    break
                }
            }
            if (bodyRows.isEmpty()) { i++; continue }
            val rawHeaderCells = parseCells(lines[headerLineIdx], lineStarts[headerLineIdx])
            val weightPattern = Regex("^\\s*<([1-9][0-9]{0,3})>\\s*")
            val columnWeights = rawHeaderCells.map { cell ->
                weightPattern.find(cell.text)?.groupValues?.get(1)?.toIntOrNull()
            }
            val headerCells = rawHeaderCells.map { cell ->
                val match = weightPattern.find(cell.text)
                if (match == null) cell else cell.copy(
                    text = cell.text.removeRange(match.range).trim(),
                    start = (cell.start + match.value.length).coerceAtMost(cell.end)
                )
            }
            val tableStart = lineStarts[headerLineIdx]
            val tableEnd = lineStarts[k - 1] + lines[k - 1].length
            result.add(ParsedTable(headerCells, bodyRows, tableStart, tableEnd, columnWeights))
            i = k
        }
        return result
    }

    fun parseDividers(source: String): List<ParsedDivider> {
        val tables = parse(source)
        val lines = source.split("\n")
        val lineStarts = IntArray(lines.size)
        var acc = 0
        for (i in lines.indices) {
            lineStarts[i] = acc
            acc += lines[i].length + 1
        }
        val result = mutableListOf<ParsedDivider>()
        for (i in lines.indices) {
            if (!isDivider(lines[i])) continue
            val start = lineStarts[i]
            val end = start + lines[i].length
            val inTable = tables.any { start >= it.start && end <= it.end }
            if (!inTable) {
                result.add(ParsedDivider(start, end))
            }
        }
        return result
    }
}