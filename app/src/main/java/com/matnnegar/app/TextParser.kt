package com.matnnegar.app

object TextParser {

    private val edgeRegex = Regex("""^\s*(.+?)\s*-->\s*(.+?)\s*$""")

    fun parse(source: String): ParseResult {
        val topBoxes = mutableListOf<ParsedBox>()
        val allBoxes = mutableListOf<ParsedBox>()
        val errors = mutableListOf<ParseError>()

        class OpenBox(
            val title: String?,
            val start: Int,
            val titleEnd: Int,
            val depth: Int,
            val children: MutableList<ParsedBox> = mutableListOf()
        )

        val stack = ArrayDeque<OpenBox>()
        var i = 0
        val n = source.length

        while (i < n) {
            if (i + 2 < n && source[i] == '"' && source[i + 1] == '"' && source[i + 2] == '"') {
                if (i + 3 < n && source[i + 3] == '[') {
                    val titleStart = i + 4
                    val close = source.indexOf(']', titleStart)
                    if (close == -1) { i += 3; continue }
                    val title = source.substring(titleStart, close)
                    stack.addLast(OpenBox(title, i, close + 1, stack.size))
                    i = close + 1
                } else {
                    if (stack.isEmpty()) {
                        stack.addLast(OpenBox(null, i, i + 3, 0))
                    } else {
                        val closed = stack.removeLast()
                        val box = ParsedBox(
                            id = "box_${closed.start}",
                            title = closed.title,
                            depth = closed.depth,
                            startOffset = closed.start,
                            endOffset = i + 3,
                            titleEndOffset = closed.titleEnd,
                            rawBody = source.substring(closed.titleEnd, i),
                            children = closed.children.toList()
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
                titleEndOffset = closed.titleEnd,
                rawBody = source.substring(closed.titleEnd),
                children = closed.children.toList()
            )
            if (stack.isEmpty()) topBoxes.add(box)
            else stack.last().children.add(box)
            allBoxes.add(box)
        }

        return ParseResult(
            boxes = topBoxes,
            allBoxes = allBoxes.sortedBy { it.startOffset },
            messages = parseMessages(source),
            errors = errors,
            treeEdges = parseTreeEdges(source)
        )
    }

    private data class Quad(val a: Int, val b: String, val c: String, val d: Int)

    private fun parseMessages(source: String): List<ParsedMessage> {
        val result = mutableListOf<ParsedMessage>()
        var i = 0
        while (i < source.length) {
            val u = source.indexOf("[USER]", i)
            val p = source.indexOf("[PROGRAM]", i)
            if (u == -1 && p == -1) break
            val q = when {
                u == -1 -> Quad(p, "program", "[/PROGRAM]", 9)
                p == -1 -> Quad(u, "user", "[/USER]", 6)
                u < p -> Quad(u, "user", "[/USER]", 6)
                else -> Quad(p, "program", "[/PROGRAM]", 9)
            }
            val contentStart = q.a + q.d
            val closeIdx = source.indexOf(q.c, contentStart)
            if (closeIdx == -1) { i = contentStart; continue }
            result.add(ParsedMessage(
                role = q.b,
                startOffset = q.a,
                endOffset = closeIdx + q.c.length,
                content = source.substring(contentStart, closeIdx)
            ))
            i = closeIdx + q.c.length
        }
        return result
    }

    private fun parseTreeEdges(source: String): List<Pair<String, String>> {
        val edges = mutableListOf<Pair<String, String>>()
        source.lines().forEach { line ->
            edgeRegex.matchEntire(line)?.let {
                edges.add(it.groupValues[1].trim() to it.groupValues[2].trim())
            }
        }
        return edges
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
        return (children.keys - allChildren).map { build(it, emptySet()) }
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