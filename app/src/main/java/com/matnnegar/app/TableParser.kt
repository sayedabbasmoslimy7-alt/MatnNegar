package com.matnnegar.app

object TableParser {

    private const val DIVIDER = "----"

    fun isTableRow(line: String): Boolean {
        val t = line.trim()
        if (t.length < 3) return false
        if (!t.startsWith("|") || !t.endsWith("|")) return false
        return t.count { it == '|' } >= 2
    }

    fun isDivider(line: String): Boolean = line.trim() == DIVIDER

    fun parseCells(line: String, lineStart: Int): List<ParsedTableCell> {
        val t = line.trim()
        val inner = t.substring(1, t.length - 1)
        val cells = mutableListOf<ParsedTableCell>()
        val sb = StringBuilder()
        var cellStart = line.indexOf('|') + 1
        var pos = cellStart
        while (pos < line.length - 1) {
            val c = line[pos]
            if (c == '\\' && pos + 1 < line.length - 1 && line[pos + 1] == '|') {
                sb.append('|')
                pos += 2
                continue
            }
            if (c == '|') {
                cells.add(ParsedTableCell(sb.toString().trim(), cellStart, pos))
                sb.clear()
                cellStart = pos + 1
                pos++
                continue
            }
            sb.append(c)
            pos++
        }
        cells.add(ParsedTableCell(sb.toString().trim(), cellStart, line.length - 1))
        return cells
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
            while (k < lines.size && isTableRow(lines[k])) {
                val cells = parseCells(lines[k], lineStarts[k])
                bodyRows.add(ParsedTableRow(cells, lineStarts[k], lineStarts[k] + lines[k].length))
                k++
            }
            if (bodyRows.isEmpty()) { i++; continue }
            val headerCells = parseCells(lines[headerLineIdx], lineStarts[headerLineIdx])
            val tableStart = lineStarts[headerLineIdx]
            val tableEnd = lineStarts[k - 1] + lines[k - 1].length
            result.add(ParsedTable(headerCells, bodyRows, tableStart, tableEnd))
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