package com.matnnegar.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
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
    val text: String = ""
)

@Composable
fun StructuredPreview(source: String) {
    val parsed = TextParser.parse(source)
    val events = mutableListOf<PreviewEvent>()
    parsed.boxes.forEach { events += PreviewEvent(it.startOffset, it.endOffset, "box", box = it) }
    parsed.messages.forEach { events += PreviewEvent(it.startOffset, it.endOffset, "message", message = it) }
    parsed.tables.forEach { events += PreviewEvent(it.start, it.end, "table", table = it) }
    parsed.headings.forEach { events += PreviewEvent(it.start, it.end, "heading", heading = it) }
    parsed.dividers.forEach { events += PreviewEvent(it.start, it.end, "divider") }
    parsed.links.forEach { events += PreviewEvent(it.start, it.end, "link", link = it) }

    val blocked = events.map { it.start until it.end }
    var offset = 0
    source.split('\n').forEach { line ->
        val end = offset + line.length
        if (line.isNotBlank() && blocked.none { offset < it.last + 1 && end > it.first }) {
            val match = Regex("^\\s*(.+?)\\s*-->\\s*(.+?)\\s*$").matchEntire(line)
            if (match != null) {
                val from = match.groupValues[1].trim()
                val to = match.groupValues[2].trim()
                events += PreviewEvent(offset, end, "tree", text = "$from\u0000$to")
            } else {
                events += PreviewEvent(offset, end, "paragraph", text = line)
            }
        }
        offset = end + 1
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (events.isEmpty()) {
            Text("پیش‌نمایش سند خالی است", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        events.sortedBy { it.start }.forEach { event ->
            when (event.kind) {
                "box" -> event.box?.let { BoxPreview(source, it) }
                "message" -> event.message?.let { MessagePreview(it) }
                "table" -> event.table?.let { TablePreview(it) }
                "heading" -> event.heading?.let {
                    Text(it.text, fontSize = headingFontSizeSp(it.level).sp, fontWeight = headingFontWeight(it.level))
                }
                "divider" -> HorizontalDivider()
                "link" -> event.link?.let {
                    Text("🌐  \${it.displayText}", color = MaterialTheme.colorScheme.primary)
                }
                "tree" -> {
                    val parts = event.text.split('\u0000')
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text("├─ \${parts.getOrElse(0) { "" }}  →  \${parts.getOrElse(1) { "" }}", Modifier.padding(10.dp), fontFamily = FontFamily.Monospace)
                        }
                    }
                }
                else -> Text(event.text, fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun BoxPreview(source: String, box: ParsedBox) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!box.title.isNullOrBlank()) Text(box.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            if (box.isCode) {
                Text(colorizeCode(box.rawBody, Languages.lookup(box.language)), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            } else {
                var cursor = box.titleEndOffset
                box.children.sortedBy { it.startOffset }.forEach { child ->
                    if (child.startOffset > cursor) {
                        Text(source.substring(cursor, child.startOffset), fontSize = 15.sp)
                    }
                    BoxPreview(source, child)
                    cursor = maxOf(cursor, child.endOffset)
                }
                if (cursor < box.endOffset - 3) {
                    val bodyEnd = (box.endOffset - 3).coerceAtLeast(cursor)
                    if (bodyEnd > cursor) Text(source.substring(cursor, bodyEnd), fontSize = 15.sp)
                }
            }
        }
    }
}

@Composable
private fun MessagePreview(message: ParsedMessage) {
    val user = message.role == "user"
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (user) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(if (user) "کاربر" else "برنامه", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(message.content)
        }
    }
}

@Composable
private fun TablePreview(table: ParsedTable) {
    val weights = table.columnWeights
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            table.header.forEachIndexed { index, cell ->
                val w = weights.getOrNull(index)
                Text(
                    cell.text,
                    modifier = if (w != null) Modifier.weight(w.toFloat()).padding(8.dp) else Modifier.padding(8.dp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        HorizontalDivider()
        table.rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val count = maxOf(table.header.size, row.cells.size)
                repeat(count) { index ->
                    val cell = row.cells.getOrNull(index)
                    val w = weights.getOrNull(index)
                    Text(
                        cell?.text.orEmpty(),
                        modifier = if (w != null) Modifier.weight(w.toFloat()).padding(8.dp) else Modifier.padding(8.dp),
                        fontSize = 14.sp
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
