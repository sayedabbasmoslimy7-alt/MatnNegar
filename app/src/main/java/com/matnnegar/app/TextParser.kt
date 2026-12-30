package com.matnnegar.app

object TextParser {

    private val edgeRegex = Regex("""^\s*(.+?)\s*-->\s*(.+?)\s*$""")
    private val linkRegex = Regex("""(?:پیوند|link)\[([^\]]*)]\(([^)\s]+)\)""")

    fun parse(source: String): ParseResult {
        val topBoxes = mutableListOf<ParsedBox>()
        val allBoxes = mutableListOf<ParsedBox>()
        val errors = mutableListOf<ParseError>()

        class OpenBox(
            val title: String?,
            val start: Int,
            val titleEnd: Int,
            val depth: Int,
            val isCode: Boolean,
            val language: String?,
            val children: MutableList<ParsedBox> = mutableListOf()
        )

        val stack = ArrayDeque<OpenBox>()
        var i = 0
        val n = source.length
        var inCodeBoxDepth = -1

        while (i < n) {
            if (inCodeBoxDepth >= 0) {
                if (i + 2 < n && source[i] == '"' && source[i + 1] == '"' && source[i + 2] == '"') {
                    val closed = stack.removeLast()
                    val box = ParsedBox(
                        id = "box_${closed.start}",
                        title = closed.title,
                        depth = closed.depth,
                        startOffset = closed.start,
                        endOffset = i + 3,
                        contentEndOffset = i,
                        titleEndOffset = closed.titleEnd,
                        rawBody = source.substring(closed.titleEnd, i),
                        children = emptyList(),
                        isCode = true,
                        language = closed.language
                    )
                    if (stack.isEmpty()) topBoxes.add(box)
                    else stack.last().children.add(box)
                    allBoxes.add(box)
                    inCodeBoxDepth = -1
                    i += 3
                } else i++
                continue
            }

            if (i + 2 < n && source[i] == '"' && source[i + 1] == '"' && source[i + 2] == '"') {
                if (i + 3 < n && source[i + 3] == '[') {
                    val titleStart = i + 4
                    val close = source.indexOf(']', titleStart)
                    if (close == -1) { i += 3; continue }
                    val title = source.substring(titleStart, close)
                    val spec = Languages.lookup(title)
                    val isCode = spec != null
                    stack.addLast(OpenBox(title, i, close + 1, stack.size, isCode, spec?.name))
                    i = close + 1
                    if (isCode) inCodeBoxDepth = stack.size
                } else {
                    if (stack.isEmpty()) {
                        stack.addLast(OpenBox(null, i, i + 3, 0, false, null))
                    } else {
                        val closed = stack.removeLast()
                        val box = ParsedBox(
                            id = "box_${closed.start}",
                            title = closed.title,
                            depth = closed.depth,
                            startOffset = closed.start,
                            endOffset = i + 3,
                            contentEndOffset = i,
                            titleEndOffset = closed.titleEnd,
                            rawBody = source.substring(closed.titleEnd, i),
                            children = closed.children.toList(),
                            isCode = closed.isCode,
                            language = closed.language
                        )
                        if (stack.isEmpty()) topBoxes.add(box)
                        else stack.last().children.add(box)
                        allBoxes.add(box)
                    }
                    i += 3
                }
            } else i++
        }

        while (stack.isNotEmpty()) {
            val closed = stack.removeLast()
            errors.add(ParseError(
                "جعبه ناقص: ${closed.title ?: "بدون عنوان"}",
                closed.start,
                lineOf(source, closed.start)
            ))
            val box = ParsedBox(
                id = "box_${closed.start}",
                title = closed.title,
                depth = closed.depth,
                startOffset = closed.start,
                endOffset = source.length,
                contentEndOffset = source.length,
                titleEndOffset = closed.titleEnd,
                rawBody = source.substring(closed.titleEnd),
                children = closed.children.toList(),
                isCode = closed.isCode,
                language = closed.language
            )
            if (stack.isEmpty()) topBoxes.add(box)
            else stack.last().children.add(box)
            allBoxes.add(box)
        }

        val codeRanges = allBoxes.filter { it.isCode }.map { it.startOffset to it.endOffset }

        val treeEdges = parseTreeEdges(source, codeRanges)
        val messages = parseMessages(source, codeRanges)
        val links = parseLinks(source, codeRanges)
        val tables = TableParser.parse(source).filter { table ->
            !codeRanges.any { table.start >= it.first && table.end <= it.second }
        }
        val dividers = TableParser.parseDividers(source).filter { d ->
            !codeRanges.any { d.start >= it.first && d.end <= it.second }
        }
        val headings = parseHeadings(source, codeRanges)

        return ParseResult(
            boxes = topBoxes,
            allBoxes = allBoxes.sortedBy { it.startOffset },
            messages = messages,
            errors = errors,
            treeEdges = treeEdges,
            links = links,
            headings = headings,
            dividers = dividers,
            tables = tables
        )
    }

    private fun inCode(offset: Int, codeRanges: List<Pair<Int, Int>>): Boolean =
        codeRanges.any { offset >= it.first && offset < it.second }

    private data class Quad(val a: Int, val b: String, val c: String, val d: Int)

    private fun parseMessages(
        source: String,
        codeRanges: List<Pair<Int, Int>>
    ): List<ParsedMessage> {
        val result = mutableListOf<ParsedMessage>()
        val openTokens = listOf(
            "[USER]" to ("user" to "[/USER]"),
            "[کاربر]" to ("user" to "[/کاربر]"),
            "[PROGRAM]" to ("program" to "[/PROGRAM]"),
            "[برنامه]" to ("program" to "[/برنامه]")
        )
        var i = 0
        while (i < source.length) {
            if (inCode(i, codeRanges)) { i++; continue }
            var bestIdx = -1
            var bestOpen = ""
            var bestClose = ""
            var bestRole = ""
            for ((open, closeInfo) in openTokens) {
                val idx = source.indexOf(open, i)
                if (idx >= 0 && (bestIdx == -1 || idx < bestIdx)) {
                    bestIdx = idx
                    bestOpen = open
                    bestClose = closeInfo.second
                    bestRole = closeInfo.first
                }
            }
            if (bestIdx == -1) break
            if (inCode(bestIdx, codeRanges)) { i = bestIdx + bestOpen.length; continue }
            val contentStart = bestIdx + bestOpen.length
            val closeIdx = source.indexOf(bestClose, contentStart)
            if (closeIdx == -1) { i = contentStart; continue }
            if (!inCode(closeIdx, codeRanges)) {
                result.add(ParsedMessage(
                    role = bestRole,
                    startOffset = bestIdx,
                    endOffset = closeIdx + bestClose.length,
                    content = source.substring(contentStart, closeIdx)
                ))
                i = closeIdx + bestClose.length
            } else i = contentStart
        }
        return result
    }

    private fun parseTreeEdges(
        source: String,
        codeRanges: List<Pair<Int, Int>>
    ): List<Pair<String, String>> {
        val edges = mutableListOf<Pair<String, String>>()
        var pos = 0
        while (pos <= source.length) {
            val nl = source.indexOf('\n', pos)
            val lineEnd = if (nl == -1) source.length else nl
            if (!inCode(pos, codeRanges)) {
                val line = source.substring(pos, lineEnd)
                edgeRegex.matchEntire(line)?.let {
                    val from = it.groupValues[1].trim()
                    val to = it.groupValues[2].trim()
                    if (from.isNotEmpty() && to.isNotEmpty()) {
                        edges.add(from to to)
                    }
                }
            }
            if (nl == -1) break
            pos = nl + 1
        }
        return edges
    }

    private fun parseLinks(
        source: String,
        codeRanges: List<Pair<Int, Int>>
    ): List<ParsedLink> {
        val result = mutableListOf<ParsedLink>()
        for (m in linkRegex.findAll(source)) {
            val start = m.range.first
            if (inCode(start, codeRanges)) continue
            val display = m.groupValues[1]
            val url = m.groupValues[2]
            if (!url.startsWith("http://", true) &&
                !url.startsWith("https://", true) &&
                !url.startsWith("mailto:", true)
            ) continue
            val keyword = m.value.substringBefore('[')
            result.add(ParsedLink(
                start = start,
                end = m.range.last + 1,
                displayText = display.ifBlank { url },
                url = url,
                keyword = keyword
            ))
        }
        return result
    }

    private fun parseHeadings(
        source: String,
        codeRanges: List<Pair<Int, Int>>
    ): List<ParsedHeading> {
        val result = mutableListOf<ParsedHeading>()
        var pos = 0
        while (pos <= source.length) {
            val nl = source.indexOf('\n', pos)
            val lineEnd = if (nl == -1) source.length else nl
            if (!inCode(pos, codeRanges)) {
                val line = source.substring(pos, lineEnd)
                val h = parseHeading(line, pos)
                if (h != null) {
                    val headingStart = pos + (line.length - line.trimStart().length)
                    result.add(ParsedHeading(h.level, h.text, headingStart, lineEnd))
                }
            }
            if (nl == -1) break
            pos = nl + 1
        }
        return result
    }

    fun treeRoots(edges: List<Pair<String, String>>): List<TreeNode> {
        val children = linkedMapOf<String, MutableList<String>>()
        val allChildren = mutableSetOf<String>()
        edges.forEach { (a, b) ->
            children.getOrPut(a) { mutableListOf() }.add(b)
            allChildren.add(b)
        }
        fun build(name: String, path: Set<String>): TreeNode {
            if (name in path) return TreeNode(name, emptyList())
            val newPath = path + name
            return TreeNode(name, children[name].orEmpty().distinct().map { build(it, newPath) })
        }
        val roots = (children.keys - allChildren).toMutableList()
        val visited = mutableSetOf<String>()
        fun collect(name: String, path: Set<String>): TreeNode {
            if (name in path) return TreeNode(name, emptyList())
            visited.add(name)
            return TreeNode(name, children[name].orEmpty().distinct().map { collect(it, path + name) })
        }
        val result = roots.map { collect(it, emptySet()) }.toMutableList()
        children.keys.forEach { name ->
            if (name !in visited) result += collect(name, emptySet())
        }
        return result
    }

    private fun lineOf(source: String, offset: Int): Int {
        if (offset <= 0) return 1
        var line = 1
        for (i in 0 until minOf(offset, source.length)) {
            if (source[i] == '\n') line++
        }
        return line
    }
}