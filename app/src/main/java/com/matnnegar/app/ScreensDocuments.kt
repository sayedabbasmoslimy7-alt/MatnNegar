package com.matnnegar.app

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentListScreen(
    store: LocalStore,
    refreshKey: Int,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit
) {
    var localRefresh by remember { mutableStateOf(0) }
    val currentDocs = remember(refreshKey, localRefresh) { store.documents() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("متن‌نگار", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "جستجو") }
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "تنظیمات") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNew) { Icon(Icons.Default.Add, "سند جدید") }
        }
    ) { padding ->
        if (currentDocs.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Description, null,
                        Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Text("هنوز سندی ندارید", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "روی + بزنید تا اولین سند را بسازید",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(currentDocs, key = { it.id }) { doc ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(doc.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(doc.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(
                                    doc.body.take(80).ifBlank { "سند خالی" }.replace('\n', ' '),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    maxLines = 2
                                )
                            }
                            IconButton(onClick = {
                                store.deleteDocument(doc.id)
                                localRefresh++
                            }) {
                                Icon(
                                    Icons.Default.Delete,
                                    "حذف",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(store: LocalStore, docId: String, onBack: () -> Unit) {
    val loaded = remember { store.document(docId) }
    if (loaded == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val doc = loaded

    var title by remember { mutableStateOf(doc.title) }
    var body by remember { mutableStateOf(TextFieldValue(doc.body)) }
    var tab by remember { mutableStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var addMenuOpen by remember { mutableStateOf(false) }
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun save(silent: Boolean = false) {
        val updated = doc.copy(
            title = title.ifBlank { "بدون عنوان" },
            body = body.text,
            updated = System.currentTimeMillis()
        )
        store.saveDocument(updated)
        if (!silent) scope.launch { snackbarHost.showSnackbar("ذخیره شد") }
    }

    BackHandler {
        save(silent = true)
        onBack()
    }

    fun insertAtCursor(snippet: String) {
        val sel = body.selection
        val text = body.text
        val start = minOf(sel.start, sel.end).coerceIn(0, text.length)
        val end = maxOf(sel.start, sel.end).coerceIn(0, text.length)
        val newText = text.substring(0, start) + snippet + text.substring(end)
        val pos = start + snippet.length
        body = TextFieldValue(newText, TextRange(pos, pos))
        tab = 0
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title.ifBlank { "بدون عنوان" }, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { save(silent = true); onBack() }) {
                        Icon(Icons.Default.ArrowBack, "بازگشت")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { addMenuOpen = true }) {
                            Icon(Icons.Default.Add, "درج")
                        }
                        DropdownMenu(
                            expanded = addMenuOpen,
                            onDismissRequest = { addMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("جعبه خالی") },
                                onClick = {
                                    addMenuOpen = false
                                    insertAtCursor("\"\"\"[عنوان]\n\n\"\"\"\n")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("جعبه کد Python") },
                                onClick = {
                                    addMenuOpen = false
                                    insertAtCursor("\"\"\"[python]\n\n\"\"\"\n")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("پیام کاربر") },
                                onClick = {
                                    addMenuOpen = false
                                    insertAtCursor("[USER]\n\n[/USER]\n")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("پیام برنامه") },
                                onClick = {
                                    addMenuOpen = false
                                    insertAtCursor("[PROGRAM]\n\n[/PROGRAM]\n")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("یال درختی") },
                                onClick = {
                                    addMenuOpen = false
                                    insertAtCursor("A --> B\n")
                                }
                            )
                        }
                    }
                    IconButton(onClick = { save() }) { Icon(Icons.Default.Save, "ذخیره") }
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "بیشتر") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("خروجی TXT") },
                            onClick = {
                                menuOpen = false
                                shareText(context, title, body.text, "text/plain")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("خروجی JSON") },
                            onClick = {
                                menuOpen = false
                                shareText(
                                    context,
                                    "$title.json",
                                    buildJson(title, body.text),
                                    "application/json"
                                )
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("خروجی HTML") },
                            onClick = {
                                menuOpen = false
                                shareText(
                                    context,
                                    "$title.html",
                                    buildHtml(title, body.text),
                                    "text/html"
                                )
                            }
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("ویرایش") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("پیش‌نمایش") })
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("تاریخچه") })
            }
            when (tab) {
                0 -> EditorTab(title, { title = it }, body, { body = it })
                1 -> PreviewTab(body.text)
                2 -> HistoryTab(store, docId, onRestore = { rev ->
                    title = rev.title
                    body = TextFieldValue(rev.body)
                    tab = 0
                })
            }
        }
    }
}

@Composable
private fun EditorTab(
    title: String,
    onTitle: (String) -> Unit,
    body: TextFieldValue,
    onBody: (TextFieldValue) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .padding(12.dp)
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitle,
            label = { Text("عنوان سند") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = body,
            onValueChange = onBody,
            label = { Text("متن") },
            modifier = Modifier.fillMaxSize(),
            visualTransformation = SyntaxLtrTransformation(),
            textStyle = LocalTextStyle.current.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp
            )
        )
    }
}

private fun isLtrLine(line: String): Boolean {
    val t = line.trimStart()
    if (t.isEmpty()) return false
    val c = t[0]
    return c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' ||
        t.startsWith("\"\"\"") ||
        t.startsWith("[USER]") || t.startsWith("[/USER]") ||
        t.startsWith("[PROGRAM]") || t.startsWith("[/PROGRAM]") ||
        t.startsWith("[") || t.startsWith("]") ||
        t.startsWith("{") || t.startsWith("<")
}

private class SyntaxLtrTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val sb = StringBuilder()
        val map = IntArray(raw.length + 1)
        var lineStart = 0
        while (true) {
            val nl = raw.indexOf('\n', lineStart)
            val lineEnd = if (nl == -1) raw.length else nl
            val line = raw.substring(lineStart, lineEnd)
            if (isLtrLine(line)) sb.append('\u200E')
            val transStart = sb.length
            sb.append(line)
            for (k in lineStart..lineEnd) {
                map[k] = transStart + (k - lineStart)
            }
            if (nl == -1) break
            sb.append('\n')
            lineStart = nl + 1
        }
        val transformed = AnnotatedString(sb.toString())
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val o = offset.coerceIn(0, raw.length)
                return map[o]
            }

            override fun transformedToOriginal(offset: Int): Int {
                val t = offset.coerceIn(0, sb.length)
                var best = 0
                for (i in map.indices) {
                    if (map[i] <= t) best = i else break
                }
                return best
            }
        }
        return TransformedText(transformed, mapping)
    }
}

private data class TreeEdge(val start: Int, val end: Int, val from: String, val to: String)
private data class TreeBlockSpan(val start: Int, val end: Int, val edges: List<Pair<String, String>>)

private sealed class PreviewBlock {
    data class Plain(val text: String) : PreviewBlock()
    data class BoxBlock(val box: ParsedBox) : PreviewBlock()
    data class MessageBlock(val msg: ParsedMessage) : PreviewBlock()
    data class TreeBlock(val edges: List<Pair<String, String>>, val start: Int, val end: Int) : PreviewBlock()
}

private fun scanTreeEdges(source: String): List<TreeEdge> {
    val regex = Regex("""^\s*(.+?)\s*-->\s*(.+?)\s*$""")
    val result = mutableListOf<TreeEdge>()
    var pos = 0
    while (pos <= source.length) {
        val nl = source.indexOf('\n', pos)
        val lineEnd = if (nl == -1) source.length else nl
        val line = source.substring(pos, lineEnd)
        val m = regex.matchEntire(line)
        if (m != null) {
            val from = m.groupValues[1].trim()
            val to = m.groupValues[2].trim()
            if (from.isNotEmpty() && to.isNotEmpty()) {
                result.add(TreeEdge(pos, lineEnd, from, to))
            }
        }
        if (nl == -1) break
        pos = nl + 1
    }
    return result
}

private fun groupTreeBlocks(edges: List<TreeEdge>, source: String): List<TreeBlockSpan> {
    if (edges.isEmpty()) return emptyList()
    val blocks = mutableListOf<TreeBlockSpan>()
    var currentEdges = mutableListOf<Pair<String, String>>()
    var blockStart = edges.first().start
    var blockEnd = edges.first().end
    var prevEnd = edges.first().end
    currentEdges.add(edges.first().from to edges.first().to)
    for (i in 1 until edges.size) {
        val e = edges[i]
        val between = source.substring(prevEnd, e.start)
        if (between.trim().isEmpty()) {
            currentEdges.add(e.from to e.to)
            blockEnd = e.end
        } else {
            blocks.add(TreeBlockSpan(blockStart, blockEnd, currentEdges.toList()))
            currentEdges = mutableListOf(e.from to e.to)
            blockStart = e.start
            blockEnd = e.end
        }
        prevEnd = e.end
    }
    blocks.add(TreeBlockSpan(blockStart, blockEnd, currentEdges.toList()))
    return blocks
}

private fun buildPreviewBlocks(
    source: String,
    parsed: ParseResult,
    treeBlocks: List<TreeBlockSpan>
): List<PreviewBlock> {
    val events = mutableListOf<Pair<Int, PreviewBlock>>()
    parsed.boxes.forEach { events.add(it.startOffset to PreviewBlock.BoxBlock(it)) }
    parsed.messages.forEach { msg ->
        val insideBox = parsed.boxes.any {
            msg.startOffset >= it.startOffset && msg.endOffset <= it.endOffset
        }
        if (!insideBox) events.add(msg.startOffset to PreviewBlock.MessageBlock(msg))
    }
    treeBlocks.forEach { tb ->
        val insideBox = parsed.boxes.any {
            tb.start >= it.startOffset && tb.end <= it.endOffset
        }
        if (!insideBox) events.add(tb.start to PreviewBlock.TreeBlock(tb.edges, tb.start, tb.end))
    }
    events.sortBy { it.first }

    val result = mutableListOf<PreviewBlock>()
    var pos = 0
    events.forEach { (start0, block) ->
        val start = start0.coerceIn(pos, source.length)
        if (start > pos) result.add(PreviewBlock.Plain(source.substring(pos, start)))
        result.add(block)
        val end = when (block) {
            is PreviewBlock.BoxBlock -> block.box.endOffset
            is PreviewBlock.MessageBlock -> block.msg.endOffset
            is PreviewBlock.TreeBlock -> block.end
            else -> start
        }
        pos = maxOf(pos, end.coerceIn(0, source.length))
    }
    if (pos < source.length) result.add(PreviewBlock.Plain(source.substring(pos)))
    return result
}

private fun buildBoxParts(
    box: ParsedBox,
    source: String,
    allMessages: List<ParsedMessage>,
    treeBlocks: List<TreeBlockSpan>
): List<PreviewBlock> {
    val closedWithTriple = box.endOffset in 3..source.length &&
        source.substring(box.endOffset - 3, box.endOffset) == "\"\"\""
    val bodyEnd = if (closedWithTriple) box.endOffset - 3 else box.endOffset
    val start = box.titleEndOffset.coerceIn(0, source.length)
    val end = bodyEnd.coerceIn(start, source.length)

    val events = mutableListOf<Pair<Int, PreviewBlock>>()
    box.children.forEach { events.add(it.startOffset to PreviewBlock.BoxBlock(it)) }
    allMessages.forEach { msg ->
        if (msg.startOffset >= start && msg.endOffset <= end) {
            val inChild = box.children.any {
                msg.startOffset >= it.startOffset && msg.endOffset <= it.endOffset
            }
            if (!inChild) events.add(msg.startOffset to PreviewBlock.MessageBlock(msg))
        }
    }
    treeBlocks.forEach { tb ->
        if (tb.start >= start && tb.end <= end) {
            val inChild = box.children.any {
                tb.start >= it.startOffset && tb.end <= it.endOffset
            }
            if (!inChild) events.add(tb.start to PreviewBlock.TreeBlock(tb.edges, tb.start, tb.end))
        }
    }
    events.sortBy { it.first }

    val result = mutableListOf<PreviewBlock>()
    var pos = start
    events.forEach { (s0, block) ->
        val s = s0.coerceIn(pos, end)
        if (s > pos) result.add(PreviewBlock.Plain(source.substring(pos, s)))
        result.add(block)
        val blockEnd = when (block) {
            is PreviewBlock.BoxBlock -> block.box.endOffset
            is PreviewBlock.MessageBlock -> block.msg.endOffset
            is PreviewBlock.TreeBlock -> block.end
            else -> s
        }
        pos = maxOf(pos, blockEnd.coerceIn(0, end))
    }
    if (pos < end) result.add(PreviewBlock.Plain(source.substring(pos, end)))
    return result
}

@Composable
private fun PreviewTab(source: String) {
    val parsed = remember(source) { TextParser.parse(source) }
    val treeBlocks = remember(source) { groupTreeBlocks(scanTreeEdges(source), source) }
    val blocks = remember(source, parsed, treeBlocks) {
        buildPreviewBlocks(source, parsed, treeBlocks)
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (parsed.errors.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(12.dp).fillMaxWidth()) {
                        Text(
                            "خطاها",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        parsed.errors.forEach {
                            Text(
                                "خط ${it.line}: ${it.message}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        items(blocks) { block ->
            when (block) {
                is PreviewBlock.Plain -> {
                    Column(Modifier.fillMaxWidth()) {
                        for (line in block.text.split("\n")) {
                            DirectionalLine(line)
                        }
                    }
                }

                is PreviewBlock.BoxBlock -> {
                    BoxView(block.box, source, parsed.messages, treeBlocks, 0)
                }

                is PreviewBlock.MessageBlock -> {
                    if (block.msg.role == "user") UserBubble(block.msg.content)
                    else ProgramMessage(block.msg.content)
                }

                is PreviewBlock.TreeBlock -> {
                    TreeBlockView(block.edges)
                }
            }
        }
    }
}

@Composable
private fun DirectionalLine(line: String) {
    val ltr = isLtrLine(line)
    val dir = if (ltr) LayoutDirection.Ltr else LayoutDirection.Rtl
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        Text(
            text = line.ifEmpty { " " },
            modifier = Modifier.fillMaxWidth(),
            style = LocalTextStyle.current.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp
            ),
            textAlign = TextAlign.Start
        )
    }
}

@Composable
private fun BoxView(
    box: ParsedBox,
    source: String,
    messages: List<ParsedMessage>,
    treeBlocks: List<TreeBlockSpan>,
    indent: Int
) {
    val clipboard = LocalClipboardManager.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (indent * 12).dp, top = 4.dp, bottom = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(10.dp).fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    box.title ?: "(بدون عنوان)",
                    fontWeight = if (indent == 0) FontWeight.Bold else FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { clipboard.setText(AnnotatedString(box.rawBody)) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        "کپی بدنه جعبه",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            val parts = buildBoxParts(box, source, messages, treeBlocks)
            for (part in parts) {
                when (part) {
                    is PreviewBlock.Plain -> {
                        for (line in part.text.split("\n")) {
                            DirectionalLine(line)
                        }
                    }

                    is PreviewBlock.BoxBlock -> {
                        BoxView(part.box, source, messages, treeBlocks, indent + 1)
                    }

                    is PreviewBlock.MessageBlock -> {
                        if (part.msg.role == "user") UserBubble(part.msg.content)
                        else ProgramMessage(part.msg.content)
                    }

                    is PreviewBlock.TreeBlock -> {
                        TreeBlockView(part.edges)
                    }
                }
            }
        }
    }
}

@Composable
private fun TreeBlockView(edges: List<Pair<String, String>>) {
    val roots = remember(edges) { TextParser.treeRoots(edges) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        roots.forEach { TreeRootNode(it, 0) }
    }
}

@Composable
private fun UserBubble(content: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            Text(
                content,
                Modifier.padding(12.dp),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun ProgramMessage(content: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Text(content, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TreeRootNode(node: TreeNode, indent: Int) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = (indent * 16).dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (indent == 0) "•" else "↳",
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(6.dp))
            Text(
                node.name,
                fontWeight = if (indent == 0) FontWeight.Bold else FontWeight.Normal
            )
        }
        node.children.forEach { TreeRootNode(it, indent + 1) }
    }
}

@Composable
private fun HistoryTab(store: LocalStore, docId: String, onRestore: (TfRevision) -> Unit) {
    var refresh by remember { mutableStateOf(0) }
    val revs = remember(refresh) { store.revisions(docId) }
    if (revs.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "هنوز نسخه‌ای ذخیره نشده",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(revs, key = { it.id }) { rev ->
            val date = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(rev.timestamp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    Modifier.padding(12.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(rev.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(
                            date,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            rev.body.take(60).replace('\n', ' '),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    TextButton(onClick = { onRestore(rev); refresh++ }) {
                        Text("بازیابی")
                    }
                }
            }
        }
    }
}

private fun buildJson(title: String, body: String): String {
    val eTitle = title.replace("\\", "\\\\").replace("\"", "\\\"")
    val eBody = body.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
    return "{\"title\":\"$eTitle\",\"body\":\"$eBody\"}"
}

private fun buildHtml(title: String, body: String): String {
    val eTitle = title.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    val eBody = body.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    return "<!DOCTYPE html><html dir=\"auto\"><head><meta charset=\"utf-8\"><title>$eTitle</title></head><body><h1>$eTitle</h1><pre>$eBody</pre></body></html>"
}

private fun shareText(context: Context, subject: String, text: String, mime: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری"))
}