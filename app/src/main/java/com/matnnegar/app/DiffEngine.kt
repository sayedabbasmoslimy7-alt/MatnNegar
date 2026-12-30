package com.matnnegar.app

object DiffEngine {
    /**
     * Line-based LCS diff. For very large documents, bounds memory and reports a
     * concise fallback rather than allocating an unbounded matrix.
     */
    fun diff(previous: String, current: String, maxCells: Long = 1_000_000): List<String> {
        val oldLines = previous.split('\n')
        val newLines = current.split('\n')
        val cells = oldLines.size.toLong() * newLines.size.toLong()
        if (cells > maxCells) {
            val prefix = oldLines.zip(newLines).takeWhile { it.first == it.second }.map { "  ${it.first}" }
            return prefix + listOf("… تفاوت سند بزرگ است؛ مقایسه کامل محدود شد.")
        }

        val lcs = Array(oldLines.size + 1) { IntArray(newLines.size + 1) }
        for (i in oldLines.indices.reversed()) {
            for (j in newLines.indices.reversed()) {
                lcs[i][j] = if (oldLines[i] == newLines[j]) {
                    1 + lcs[i + 1][j + 1]
                } else {
                    maxOf(lcs[i + 1][j], lcs[i][j + 1])
                }
            }
        }

        val result = mutableListOf<String>()
        var i = 0
        var j = 0
        while (i < oldLines.size || j < newLines.size) {
            when {
                i < oldLines.size && j < newLines.size && oldLines[i] == newLines[j] -> {
                    result += "  ${oldLines[i]}"
                    i++
                    j++
                }
                i < oldLines.size && (j == newLines.size || lcs[i + 1][j] >= lcs[i][j + 1]) -> {
                    result += "- ${oldLines[i]}"
                    i++
                }
                j < newLines.size -> {
                    result += "+ ${newLines[j]}"
                    j++
                }
            }
        }
        return result
    }
}
