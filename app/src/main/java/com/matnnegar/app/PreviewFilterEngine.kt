package com.matnnegar.app

object PreviewFilterEngine {
    fun matches(source: String, start: Int, end: Int, query: String): Boolean {
        if (query.isBlank()) return true
        val safeStart = start.coerceIn(0, source.length)
        val safeEnd = end.coerceIn(safeStart, source.length)
        return source.substring(safeStart, safeEnd).contains(query, ignoreCase = true)
    }
}
