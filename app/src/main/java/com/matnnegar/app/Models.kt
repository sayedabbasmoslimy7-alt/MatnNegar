package com.matnnegar.app

data class TfDocument(
    val id: String,
    val title: String,
    val body: String,
    val updated: Long
)

data class TfRevision(
    val id: String,
    val documentId: String,
    val title: String,
    val body: String,
    val timestamp: Long
)

data class ParsedBox(
    val id: String,
    val title: String?,
    val depth: Int,
    val startOffset: Int,
    val endOffset: Int,
    val titleEndOffset: Int,
    val rawBody: String,
    val children: List<ParsedBox>,
    val isCode: Boolean = false,
    val language: String? = null,
    val contentEndOffset: Int = endOffset
)

data class ParsedMessage(
    val role: String,
    val startOffset: Int,
    val endOffset: Int,
    val content: String
)

data class ParseError(
    val message: String,
    val offset: Int,
    val line: Int
)

data class ParsedLink(
    val start: Int,
    val end: Int,
    val displayText: String,
    val url: String,
    val keyword: String
)

data class ParsedHeading(
    val level: Int,
    val text: String,
    val start: Int,
    val end: Int
)

data class ParsedDivider(
    val start: Int,
    val end: Int
)

data class ParsedTableCell(
    val text: String,
    val start: Int,
    val end: Int
)

data class ParsedTableRow(
    val cells: List<ParsedTableCell>,
    val start: Int,
    val end: Int
)

data class ParsedTable(
    val header: List<ParsedTableCell>,
    val rows: List<ParsedTableRow>,
    val start: Int,
    val end: Int,
    val columnWeights: List<Int?> = emptyList()
)

data class ParseResult(
    val boxes: List<ParsedBox>,
    val allBoxes: List<ParsedBox>,
    val messages: List<ParsedMessage>,
    val errors: List<ParseError>,
    val treeEdges: List<Pair<String, String>>,
    val links: List<ParsedLink> = emptyList(),
    val headings: List<ParsedHeading> = emptyList(),
    val dividers: List<ParsedDivider> = emptyList(),
    val tables: List<ParsedTable> = emptyList()
)

data class SearchHit(
    val documentId: String,
    val documentTitle: String,
    val snippet: String,
    val offset: Int,
    val matchEnd: Int = offset,
    val query: String = ""
)

data class TreeNode(
    val name: String,
    val children: List<TreeNode>
)