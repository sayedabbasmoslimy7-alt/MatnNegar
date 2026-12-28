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
    val children: List<ParsedBox>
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

data class ParseResult(
    val boxes: List<ParsedBox>,
    val allBoxes: List<ParsedBox>,
    val messages: List<ParsedMessage>,
    val errors: List<ParseError>,
    val treeEdges: List<Pair<String, String>>
)

data class SearchHit(
    val documentId: String,
    val documentTitle: String,
    val snippet: String,
    val offset: Int
)

data class TreeNode(
    val name: String,
    val children: List<TreeNode>
)