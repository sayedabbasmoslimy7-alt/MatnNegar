package com.matnnegar.app

import com.matnnegar.app.data.DocumentEntity

object DocumentSearchEngine {
    fun search(documents: List<DocumentEntity>, query: String, useRegex: Boolean = false): List<SearchHit> {
        if (query.isBlank()) return emptyList()
        val orTerms = query.split(Regex("\\s+OR\\s+", RegexOption.IGNORE_CASE))
            .map { it.trim() }.filter { it.isNotEmpty() }
        val useOr = orTerms.size > 1
        val terms = if (useOr) orTerms else query.split(Regex("\\s+"))
            .map { it.trim() }.filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()

        fun find(document: DocumentEntity, term: String): IntRange? {
            if (useRegex) {
                val regex = runCatching { Regex(term, RegexOption.IGNORE_CASE) }.getOrNull() ?: return null
                return regex.find(document.body)?.range
                    ?: if (regex.containsMatchIn(document.title)) 0..-1 else null
            }
            val bodyIndex = document.body.indexOf(term, ignoreCase = true)
            if (bodyIndex >= 0) return bodyIndex until bodyIndex + term.length
            return if (document.title.contains(term, ignoreCase = true)) 0 until 0 else null
        }

        return documents.mapNotNull { document ->
            val matches = terms.map { term -> term to find(document, term) }
            val found = if (useOr) matches.firstOrNull { it.second != null }
            else if (matches.all { it.second != null }) matches.firstOrNull { it.second != null }
            else null
            val range = found?.second ?: return@mapNotNull null
            val start = range.first.coerceIn(0, document.body.length)
            val end = (range.last + 1).coerceIn(start, document.body.length)
            val snippetStart = (start - 35).coerceAtLeast(0)
            val snippetEnd = (snippetStart + 120).coerceAtMost(document.body.length)
            SearchHit(
                documentId = document.id,
                documentTitle = document.title,
                snippet = document.body.substring(snippetStart, snippetEnd).replace('\n', ' '),
                offset = start,
                matchEnd = end,
                query = found.first
            )
        }
    }
}
