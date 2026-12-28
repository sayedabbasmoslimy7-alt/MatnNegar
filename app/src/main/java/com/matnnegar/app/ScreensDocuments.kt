package com.matnnegar.app

import android.content.Context
import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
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
                    Icon(Icons.Default.Description, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Text("هنوز سندی ندارید", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("روی + بزنید تا اولین سند را بسازید", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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
                                    fontSize = 12.sp, maxLines = 2
                                )
                            }
                            IconButton(onClick = { store.deleteDocument(doc.id); localRefresh++ }) {
                                Icon(Icons.Default.Delete, "حذف", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

    fun insertAtCursor(snippet: String) {
        val sel = body.selection
        val text = body.text
        val start = minOf(sel.start, sel.end).coerceIn(0, text.length)
        val end = maxOf(sel.start, sel.end).coerceIn(0, text.length)
        val newText = text.substring(0, start) + snippet + text.substring(end)
        val pos = start + snippet.length
        body = TextFieldValue(newText, TextRange(pos, pos))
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
                    IconButton(onClick = { save() }) { Icon(Icons.Default.Save, "ذخیره") }
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "بیشتر") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("خروجی TXT") },
                            onClick = { menuOpen = false; shareText(context, title, body.text, "text/plain") }
                        )
                        DropdownMenuItem(
                            text = { Text("خروجی JSON") },
                            onClick = { menuOpen = false; shareText(context, "$title.json", buildJson(title, body.text), "application/json") }
                        )
                        DropdownMenuItem(
                            text = { Text("خروجی HTML") },
                            onClick = { menuOpen = false; shareText(context, "$title.html", buildHtml(title, body.text), "text/html") }
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
        floatingActionButton = {
            if (tab == 0) {
                var expanded by remember { mutableStateOf(false) }
                Box {
                    FloatingActionButton(onClick = { expanded = true }) { Icon(Icons.Default.Add, "درج") }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("جعبه خالی") },
                            onClick = { expanded = false; insertAtCursor("\"\"\"[عنوان]\n\n\"\"\"\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("جعبه کد Python") },
                            onClick = { expanded = false; insertAtCursor("\"\"\"[python]\n\n\"\"\"\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("پیام کاربر") },
                            onClick = { expanded = false; insertAtCursor("[USER]\n\n[/USER]\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("پیام برنامه") },
                            onClick = { expanded = false; insertAtCursor("[PROGRAM]\n\n[/PROGRAM]\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("یال درختی") },
                            onClick = { expanded = false; insertAtCursor("A --> B\n") }
                        )
                    }
                }
            }
        }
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
    Column(Modifier.fillMaxSize().padding(12.dp)) {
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
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 14.sp)
        )
    }
}

@Composable
private fun PreviewTab(source: String) {
    val parsed = remember(source) { TextParser.parse(source) }
    LazyColumn(
        Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (parsed.errors.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(12.dp).fillMaxWidth()) {
                        Text("خطاها", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        parsed.errors.forEach {
                            Text("خط ${it.line}: ${it.message}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                }
            }
        }
        if (parsed.boxes.isNotEmpty()) {
            item { Text("ساختار جعبه‌ها", fontWeight = FontWeight.Bold) }
            items(parsed.boxes) { box -> BoxTreeNode(box, 0) }
        }
        if (parsed.messages.isNotEmpty()) {
            item { Text("پیام‌ها", fontWeight = FontWeight.Bold) }
            items(parsed.messages) { msg ->
                if (msg.role == "user") UserBubble(msg.content)
                else ProgramMessage(msg.content)
            }
        }
        if (parsed.treeEdges.isNotEmpty()) {
            item { Text("درخت", fontWeight = FontWeight.Bold) }
            val roots = remember(parsed.treeEdges) { TextParser.treeRoots(parsed.treeEdges) }
            items(roots) { TreeRootNode(it, 0) }
        }
        if (parsed.boxes.isEmpty() && parsed.messages.isEmpty() && parsed.treeEdges.isEmpty() && parsed.errors.isEmpty()) {
            item { Text("چیزی برای نمایش نیست", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun BoxTreeNode(box: ParsedBox, indent: Int) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = (indent * 14).dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📦", fontSize = 14.sp)
            Spacer(Modifier.width(6.dp))
            Text(box.title ?: "(بدون عنوان)", fontWeight = if (indent == 0) FontWeight.Bold else FontWeight.Normal)
        }
        box.children.forEach { BoxTreeNode(it, indent + 1) }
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
            Text(content, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onPrimaryContainer)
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
    Column {
        Row(Modifier.padding(start = (indent * 14).dp, top = 2.dp, bottom = 2.dp)) {
            Text("•", color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(node.name, fontWeight = if (indent == 0) FontWeight.Bold else FontWeight.Normal)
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
            Text("هنوز نسخه‌ای ذخیره نشده", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(revs, key = { it.id }) { rev ->
            val date = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(rev.timestamp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(rev.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(date, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(rev.body.take(60).replace('\n', ' '), fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                    TextButton(onClick = { onRestore(rev); refresh++ }) { Text("بازیابی") }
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