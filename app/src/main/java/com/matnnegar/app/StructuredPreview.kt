package com.matnnegar.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class PreviewEvent(
    val start: Int,
    val end: Int,
    val kind: String,
    val box: ParsedBox? = null,
    val message: ParsedMessage? = null,
    val table: ParsedTable? = null,
    val heading: ParsedHeading? = null,
    val link: ParsedLink? = null,
    val treeNodes: List<TreeNode>? = null,
    val text: String = ""
)

@Composable
fun StructuredPreview(
    source: String,
    collapsedIds: Set<String> = emptySet(),
    onToggleCollapse: (String) -> Unit = {},
    onJumpToSource: (Int, Int) -> Unit = { _, _ -> },
    filterText: String = "",
    fontFamily: FontFamily = FontFamily.Default
) {
    val parsed = TextParser.parse(source)
    val events = mutableListOf<PreviewEvent>()
    parsed.boxes.forEach { events += PreviewEvent(it.startOffset, it.endOffset, "box", box = it) }
    fun isOutsideTopLevelBoxes(start: Int, end: Int): Boolean =
        parsed.boxes.none { start >= it.startOffset && end <= it.endOffset }
    parsed.messages.filter { isOutsideTopLevelBoxes(it.startOffset, it.endOffset) }
        .forEach { events += PreviewEvent(it.startOffset, it.endOffset, "message", message = it) }
    parsed.tables.filter { isOutsideTopLevelBoxes(it.start, it.end) }
        .forEach { events += PreviewEvent(it.start, it.end, "table", table = it) }
    parsed.headings.filter { isOutsideTopLevelBoxes(it.start, it.end) }
        .forEach { events += PreviewEvent(it.start, it.end, "heading", heading = it) }
    parsed.dividers.filter { isOutsideTopLevelBoxes(it.start, it.end) }
        .forEach { events += PreviewEvent(it.start, it.end, "divider") }
    parsed.links.filter { isOutsideTopLevelBoxes(it.start, it.end) }
        .forEach { events += PreviewEvent(it.start, it.end, "link", link = it) }

    var offset = 0
    var treeBlockStart = -1
    var treeBlockEnd = -1
    val treeBlockEdges = mutableListOf<Pair<String, String>>()
    val treeLineRegex = Regex("^\\s*(.+?)\\s*-->\\s*(.+?)\\s*$")
    fun flushTreeBlock() {
        if (treeBlockStart >= 0 && treeBlockEdges.isNotEmpty()) {
            events += PreviewEvent(
                treeBlockStart,
                treeBlockEnd,
                "tree",
                treeNodes = TextParser.treeRoots(treeBlockEdges)
            )
        }
        treeBlockStart = -1
        treeBlockEnd = -1
        treeBlockEdges.clear()
    }
    source.split('\n').forEach { line ->
        val end = offset + line.length
        val match = treeLineRegex.matchEntire(line)
        if (match != null && events.none { offset < it.end && end > it.start }) {
            if (treeBlockStart < 0) treeBlockStart = offset
            treeBlockEnd = end
            treeBlockEdges.add(match.groupValues[1].trim() to match.groupValues[2].trim())
        } else {
            flushTreeBlock()
        }
        offset = end + 1
    }
    flushTreeBlock()
    val blocked = events.map { it.start until it.end }
    offset = 0
    source.split('\n').forEach { line ->
        val end = offset + line.length
        if (line.isNotBlank() && blocked.none { offset < it.last + 1 && end > it.first }) {
            events += PreviewEvent(offset, end, "paragraph", text = line)
        }
        offset = end + 1
    }

    val visibleEvents = events.filter {
        PreviewFilterEngine.matches(source, it.start, it.end, filterText)
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (visibleEvents.isEmpty()) {
            Text(
                if (filterText.isBlank()) "پیش‌نمایش سند خالی است" else "بلوک منطبق پیدا نشد",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        visibleEvents.sortedBy { it.start }.forEach { event ->
            Box(
                Modifier.fillMaxWidth().clickable {
                    onJumpToSource(event.start, event.end)
                }
            ) {
                when (event.kind) {
                    "box" -> event.box?.let { BoxPreview(source, it, collapsedIds, onToggleCollapse, fontFamily, onJumpToSource) }
                    "message" -> event.message?.let { MessagePreview(it, fontFamily) }
                    "table" -> event.table?.let { TablePreview(it, fontFamily, onJumpToSource) }
                    "heading" -> event.heading?.let {
                        Text(it.text, fontSize = headingFontSizeSp(it.level).sp, fontWeight = headingFontWeight(it.level), fontFamily = fontFamily)
                    }
                    "divider" -> HorizontalDivider()
                    "link" -> event.link?.let { LinkPreview(it, fontFamily) }
                    "tree" -> TreePreview(event.treeNodes.orEmpty())
                    else -> Text(event.text, fontSize = 16.sp, fontFamily = fontFamily)
                }
            }
        }
    }
}

@Composable
private fun BoxPreview(
    source: String,
    box: ParsedBox,
    collapsedIds: Set<String>,
    onToggleCollapse: (String) -> Unit,
    fontFamily: FontFamily,
    onJumpToSource: (Int, Int) -> Unit
) {
    var expanded by androidx.compose.runtime.remember(box.id, box.id in collapsedIds) {
        androidx.compose.runtime.mutableStateOf(box.id !in collapsedIds)
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable {
            onJumpToSource(box.startOffset, box.endOffset)
        },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(box.title?.takeIf { it.isNotBlank() } ?: "جعبه", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontFamily = fontFamily)
                TextButton(onClick = { expanded = !expanded; onToggleCollapse(box.id) }) {
                    Text(if (expanded) "جمع‌کردن" else "بازکردن")
                }
            }
            if (expanded) {
                if (box.isCode) {
                    Text(colorizeCode(box.rawBody, Languages.lookup(box.language)), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                } else {
                    var cursor = box.titleEndOffset
                    box.children.sortedBy { it.startOffset }.forEach { child ->
                        if (child.startOffset > cursor) {
                            Text(source.substring(cursor, child.startOffset), fontSize = 15.sp, fontFamily = fontFamily)
                        }
                        BoxPreview(source, child, collapsedIds, onToggleCollapse, fontFamily, onJumpToSource)
                        cursor = maxOf(cursor, child.endOffset)
                    }
                    if (cursor < box.contentEndOffset) {
                        Text(source.substring(cursor, box.contentEndOffset), fontSize = 15.sp, fontFamily = fontFamily)
                    }
                }
            }
        }
    }
}


@Composable
private fun LinkPreview(link: ParsedLink, fontFamily: FontFamily) {
    val uriHandler = LocalUriHandler.current
    val target = link.url.trim()
    val allowed = target.startsWith("https://", true) ||
        target.startsWith("http://", true) ||
        target.startsWith("mailto:", true)
    TextButton(
        enabled = allowed,
        onClick = { if (allowed) runCatching { uriHandler.openUri(target) } }
    ) {
        Text("🌐  ${link.displayText}", color = MaterialTheme.colorScheme.primary, fontFamily = fontFamily)
    }
}

@Composable
private fun MessagePreview(message: ParsedMessage, fontFamily: FontFamily) {
    val user = message.role == "user"
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (user) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(if (user) "کاربر" else "برنامه", fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = fontFamily)
            Text(message.content, fontFamily = fontFamily)
        }
    }
}

@Composable
private fun TablePreview(
    table: ParsedTable,
    fontFamily: FontFamily,
    onJumpToSource: (Int, Int) -> Unit
) {
    val weights = table.columnWeights
    val columnCount = maxOf(table.header.size, table.rows.maxOfOrNull { it.cells.size } ?: 0)
    val textMeasurer = rememberTextMeasurer()
    val measureStyle = TextStyle(fontFamily = fontFamily, fontSize = 14.sp)
    val naturalLengths = (0 until columnCount).map { index ->
        val candidates = buildList<String> {
            table.header.getOrNull(index)?.text?.let { add(it) }
            table.rows.forEach { row -> row.cells.getOrNull(index)?.text?.let { add(it) } }
        }
        candidates.maxOfOrNull { text ->
            textMeasurer.measure(AnnotatedString(text), style = measureStyle).size.width.toFloat()
        }?.coerceIn(32f, 320f) ?: 48f
    }
    val autoAverage = naturalLengths.filterIndexed { index, _ -> weights.getOrNull(index) == null }
        .takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 1f
    val explicitAverage = weights.filterNotNull().takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: 1f
    val resolvedWeights = (0 until columnCount).map { index ->
        weights.getOrNull(index)?.toFloat()
            ?: (naturalLengths.getOrElse(index) { autoAverage } * explicitAverage / autoAverage)
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            table.header.forEachIndexed { index, cell ->
                val w = resolvedWeights.getOrElse(index) { 1f }
                Text(
                    cell.text,
                    modifier = Modifier.weight(w).padding(8.dp).clickable {
                        onJumpToSource(cell.start, cell.end)
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = fontFamily
                )
            }
        }
        HorizontalDivider()
        table.rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val count = maxOf(table.header.size, row.cells.size)
                repeat(count) { index ->
                    val cell = row.cells.getOrNull(index)
                    val w = resolvedWeights.getOrElse(index) { 1f }
                    Text(
                        cell?.text.orEmpty(),
                        modifier = Modifier.weight(w).padding(8.dp).clickable {
                            cell?.let { onJumpToSource(it.start, it.end) }
                        },
                        fontSize = 14.sp,
                        fontFamily = fontFamily
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun TreePreview(nodes: List<TreeNode>) {
    val clipboard = LocalClipboardManager.current
    var compactMode by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val treeText = buildString {
        fun appendNode(node: TreeNode, prefix: String, last: Boolean) {
            append(prefix)
            append(if (last) "└── " else "├── ")
            append(node.name)
            append('\n')
            val nextPrefix = prefix + if (last) "    " else "│   "
            node.children.forEachIndexed { index, child ->
                appendNode(child, nextPrefix, index == node.children.lastIndex)
            }
        }
        nodes.forEachIndexed { index, node -> appendNode(node, "", index == nodes.lastIndex) }
    }.trimEnd()
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("ساختار درختی", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { compactMode = !compactMode }) {
                            Text(if (compactMode) "نمای درختی" else "نمای فشرده")
                        }
                        Button(onClick = { clipboard.setText(AnnotatedString(treeText)) }) { Text("کپی") }
                    }
                }
                if (compactMode) {
                    val paths = buildList {
                        fun collect(node: TreeNode, prefix: String) {
                            val path = if (prefix.isEmpty()) node.name else "$prefix / ${node.name}"
                            add(path)
                            node.children.forEach { collect(it, path) }
                        }
                        nodes.forEach { collect(it, "") }
                    }
                    Text(paths.joinToString("\n"), fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                } else {
                    Text(treeText, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                }
                // Keep the same per-node copy and collapse actions available in both views.
                nodes.forEach { TreeNodeActions(it) }
            }
        }
    }
}


@Composable
private fun TreeNodeActions(node: TreeNode) {
    val clipboard = LocalClipboardManager.current
    var expanded by androidx.compose.runtime.remember(node.name) {
        androidx.compose.runtime.mutableStateOf(true)
    }
    Column(
        Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(node.name, fontWeight = FontWeight.SemiBold)
            if (node.children.isNotEmpty()) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "جمع" else "بازکردن")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(node.name))
            }) { Text("کپی والد") }
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(node.children.joinToString("\n") { it.name }))
            }, enabled = node.children.isNotEmpty()) { Text("کپی فرزندان") }
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(treeSubtreeText(node)))
            }) { Text("کپی زیرشاخه") }
        }
        if (expanded) node.children.forEach { TreeNodeActions(it) }
    }
}

private fun treeSubtreeText(root: TreeNode): String = buildString {
    fun appendNode(node: TreeNode, prefix: String, isLast: Boolean) {
        append(prefix)
        append(if (isLast) "└── " else "├── ")
        append(node.name)
        append('\n')
        val next = prefix + if (isLast) "    " else "│   "
        node.children.forEachIndexed { index, child ->
            appendNode(child, next, index == node.children.lastIndex)
        }
    }
    appendNode(root, "", true)
}.trimEnd()
