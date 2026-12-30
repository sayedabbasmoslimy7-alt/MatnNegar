package com.matnnegar.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import java.text.BreakIterator
import java.util.Locale
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class EditSnapshot(
    val title: String,
    val body: TextFieldValue
)

private data class FindState(
    val query: String = "",
    val replacement: String = "",
    val matchCase: Boolean = false,
    val regex: Boolean = false,
    val wholeWord: Boolean = false,
    val activeIndex: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentListScreen(
    store: LocalStore,
    refreshKey: Int,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
    onSearch: () -> Unit,
    onUserMessages: () -> Unit,
    onSettings: () -> Unit
) {
    var localRefresh by remember { mutableStateOf(0) }
    val docs = remember(refreshKey, localRefresh) { store.documents() }
    var stats by remember { mutableStateOf<Pair<Int, Int>>(0 to 0) }
    LaunchedEffect(docs) {
        var boxes = 0
        var messages = 0
        docs.forEach {
            val p = TextParser.parse(it.body)
            boxes += p.allBoxes.size
            messages += p.messages.size
        }
        stats = boxes to messages
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("متن‌نگار", fontWeight = FontWeight.Bold)
                        if (docs.isNotEmpty()) {
                            Text(
                                "${docs.size} سند، ${stats.first} جعبه، ${stats.second} پیام",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "جستجو") }
                    IconButton(onClick = onUserMessages) { Icon(Icons.Default.Forum, "پیام‌های کاربر") }
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "تنظیمات") }
                }
            )
        },
        floatingActionButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallFloatingActionButton(
                    onClick = {
                        val now = java.util.Calendar.getInstance()
                        val title = "یادداشت %04d/%02d/%02d %02d:%02d".format(
                            now.get(java.util.Calendar.YEAR),
                            now.get(java.util.Calendar.MONTH) + 1,
                            now.get(java.util.Calendar.DAY_OF_MONTH),
                            now.get(java.util.Calendar.HOUR_OF_DAY),
                            now.get(java.util.Calendar.MINUTE)
                        )
                        val doc = TfDocument(
                            java.util.UUID.randomUUID().toString(),
                            title, "", System.currentTimeMillis()
                        )
                        store.saveDocument(doc)
                        localRefresh++
                        onOpen(doc.id)
                    }
                ) { Icon(Icons.Default.Edit, "یادداشت سریع") }
                FloatingActionButton(onClick = onNew) {
                    Icon(Icons.Default.Add, "سند جدید")
                }
            }
        }
    ) { padding ->
        if (docs.isEmpty()) {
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
                items(docs, key = { it.id }) { doc ->
                    var confirmDelete by remember { mutableStateOf(false) }
                    val parsed = remember(doc.body) { TextParser.parse(doc.body) }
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
                                if (parsed.allBoxes.isNotEmpty() || parsed.messages.isNotEmpty()) {
                                    Text(
                                        "${parsed.allBoxes.size} جعبه، ${parsed.messages.size} پیام",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(onClick = { confirmDelete = true }) {
                                Icon(Icons.Default.Delete, "حذف", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (confirmDelete) {
                        AlertDialog(
                            onDismissRequest = { confirmDelete = false },
                            title = { Text("حذف سند") },
                            text = { Text("سند «${doc.title}» حذف شود؟") },
                            confirmButton = {
                                TextButton(onClick = {
                                    store.deleteDocument(doc.id)
                                    confirmDelete = false
                                    localRefresh++
                                }) { Text("بله") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmDelete = false }) { Text("خیر") }
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    store: LocalStore,
    docId: String,
    focusStart: Int?,
    focusEnd: Int?,
    openPreviewInitially: Boolean,
    focusInPreviewInitially: Boolean,
    highlight: SelectionHighlight?,
    onClearHighlight: () -> Unit,
    onBack: () -> Unit
) {
    val loaded = remember { store.document(docId) }
    if (loaded == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val doc = loaded

    var title by remember { mutableStateOf(doc.title) }
    var savedTitle by remember(docId) { mutableStateOf(doc.title) }
    var savedBody by remember(docId) { mutableStateOf(doc.body) }
    var body by remember {
        val initialSel = if (focusStart != null && focusEnd != null) {
            TextRange(
                focusStart.coerceIn(0, doc.body.length),
                focusEnd.coerceIn(0, doc.body.length)
            )
        } else null
        mutableStateOf(TextFieldValue(doc.body, initialSel ?: TextRange.Zero))
    }
    var tab by remember { mutableStateOf(if (openPreviewInitially) 1 else 0) }
    var pendingPreviewJump by remember { mutableStateOf(focusInPreviewInitially) }
    var menuOpen by remember { mutableStateOf(false) }
    var addMenuOpen by remember { mutableStateOf(false) }
    var focusMode by remember { mutableStateOf(false) }
    var findOpen by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf(FindState()) }
    var goToLineOpen by remember { mutableStateOf(false) }
    var diffOpen by remember { mutableStateOf(false) }
    var collapsed by remember { mutableStateOf(store.loadCollapsedBoxIds(docId)) }
    val showLineNumbers = remember { store.loadShowLineNumbers() }

    val undoStack = remember { mutableStateListOf<EditSnapshot>() }
    val redoStack = remember { mutableStateListOf<EditSnapshot>() }
    var suppressSnapshot by remember { mutableStateOf(false) }

    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val saveLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(body.text.toByteArray(Charsets.UTF_8))
                }
                scope.launch { snackbarHost.showSnackbar("ذخیره شد") }
            }.onFailure {
                scope.launch { snackbarHost.showSnackbar("ذخیره ناموفق") }
            }
        }
    }

    val fontSize = remember { store.loadFontSize() }
    val lineHeight = remember { store.loadLineHeight() }

    fun snapshot() {
        if (suppressSnapshot) return
        undoStack.add(EditSnapshot(title, body))
        if (undoStack.size > 100) undoStack.removeAt(0)
        redoStack.clear()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        suppressSnapshot = true
        redoStack.add(EditSnapshot(title, body))
        title = prev.title
        body = prev.body
        suppressSnapshot = false
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        suppressSnapshot = true
        undoStack.add(EditSnapshot(title, body))
        title = next.title
        body = next.body
        suppressSnapshot = false
    }

    fun save(silent: Boolean = false) {
        val updated = doc.copy(
            title = title.ifBlank { "بدون عنوان" },
            body = body.text,
            updated = System.currentTimeMillis()
        )
        runCatching { store.saveDocument(updated) }
            .onSuccess {
                val normalizedTitle = updated.title
                if (title != normalizedTitle) title = normalizedTitle
                savedTitle = normalizedTitle
                savedBody = updated.body
                if (!silent) scope.launch { snackbarHost.showSnackbar("ذخیره شد") }
            }
            .onFailure {
                if (!silent) scope.launch { snackbarHost.showSnackbar("ذخیره ناموفق") }
            }
    }

    val hasUnsaved = body.text != savedBody || title != savedTitle

    LaunchedEffect(docId, body.text, title) {
        if (!hasUnsaved) return@LaunchedEffect
        delay(30_000)
        save(silent = true)
    }

    DisposableEffect(docId) {
        onDispose { save(silent = true) }
    }

    BackHandler {
        save(silent = true)
        onBack()
    }

    fun insertAtCursor(snippet: String) {
        snapshot()
        val sel = body.selection
        val text = body.text
        val start = minOf(sel.start, sel.end).coerceIn(0, text.length)
        val end = maxOf(sel.start, sel.end).coerceIn(0, text.length)
        val newText = text.substring(0, start) + snippet + text.substring(end)
        val pos = start + snippet.length
        body = TextFieldValue(newText, TextRange(pos, pos))
        tab = 0
    }

    fun jumpToOffset(start: Int, end: Int) {
        val len = body.text.length
        val s = start.coerceIn(0, len)
        val e = end.coerceIn(s, len)
        body = TextFieldValue(body.text, TextRange(s, e))
        tab = 0
    }

    fun applyFindMatch(matches: List<IntRange>, idx: Int) {
        if (matches.isEmpty()) return
        val i = ((idx % matches.size) + matches.size) % matches.size
        val m = matches[i]
        body = TextFieldValue(body.text, TextRange(m.first, m.last + 1))
        find = find.copy(activeIndex = i)
    }

    fun computeMatches(text: String, q: String, regex: Boolean, matchCase: Boolean, wholeWord: Boolean): List<IntRange> {
        if (q.isEmpty()) return emptyList()
        if (regex) {
            val opts = if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE)
            val re = runCatching { Regex(q, opts) }.getOrNull() ?: return emptyList()
            return re.findAll(text).map { it.range }.toList()
        }
        val pattern = if (wholeWord) Regex("\\b${Regex.escape(q)}\\b", if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
        else null
        if (pattern != null) return pattern.findAll(text).map { it.range }.toList()
        val result = mutableListOf<IntRange>()
        var start = 0
        while (true) {
            val idx = text.indexOf(q, start, ignoreCase = !matchCase)
            if (idx == -1) break
            result.add(idx..idx + q.length - 1)
            start = idx + q.length
        }
        return result
    }

    val parsed = remember(body.text) { TextParser.parse(body.text) }
    val maxDepth = remember(parsed) {
        var d = 0
        fun visit(b: ParsedBox) { if (b.depth + 1 > d) d = b.depth + 1; b.children.forEach(::visit) }
        parsed.boxes.forEach(::visit)
        d
    }
    val lineCount = remember(body.text) { if (body.text.isEmpty()) 0 else body.text.count { it == '\n' } + 1 }

    val allLinks = parsed.links.size
    val allTables = parsed.tables.size
    val imeVisible = WindowInsets.isImeVisible
    var chromeCollapsed by remember { mutableStateOf(false) }
    val editorScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && kotlin.math.abs(available.y) > 3f) {
                    chromeCollapsed = available.y < 0f
                }
                return Offset.Zero
            }
        }
    }

    Scaffold(
        topBar = {
            if (!focusMode && !imeVisible && !chromeCollapsed) {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(title.ifBlank { "بدون عنوان" }, maxLines = 1)
                            if (hasUnsaved) {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    Modifier.size(8.dp).background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(50)
                                    )
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { save(silent = true); onBack() }) {
                            Icon(Icons.Default.ArrowBack, "بازگشت")
                        }
                    },
                    actions = {
                        IconButton(onClick = { findOpen = !findOpen; if (findOpen) tab = 0 }) {
                            Icon(Icons.Default.FindReplace, "جست‌وجو و جایگزینی")
                        }
                        Box {
                            IconButton(onClick = { addMenuOpen = true }) {
                                Icon(Icons.Default.Add, "درج")
                            }
                            DropdownMenu(expanded = addMenuOpen, onDismissRequest = { addMenuOpen = false }) {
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
                                    text = { Text("جعبه JSON") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("\"\"\"[json]\n{}\n\"\"\"\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("جعبه HTML") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("\"\"\"[html]\n\n\"\"\"\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("پیام کاربر") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("[کاربر]\n\n[/کاربر]\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("پیام برنامه") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("[برنامه]\n\n[/برنامه]\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("پیوند") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("پیوند[متن](https://)\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("یال درختی") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("A --> B\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("درخت سه‌سطحی") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("A --> B\nB --> C\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("جدول خالی") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("| ستون ۱ | ستون ۲ |\n----\n|        |        |\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("خط جداکننده") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("----\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("سرتیتر #") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("# عنوان\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("سرتیتر ##") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("## عنوان فرعی\n")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("گفتگو") },
                                    onClick = {
                                        addMenuOpen = false
                                        insertAtCursor("[کاربر]\n\n[/کاربر]\n[برنامه]\n\n[/برنامه]\n")
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { save() }) { Icon(Icons.Default.Save, "ذخیره") }
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "بیشتر") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("کپی کل متن") },
                                onClick = {
                                    menuOpen = false
                                    clipboard.setText(AnnotatedString(body.text))
                                    scope.launch { snackbarHost.showSnackbar("کپی شد") }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("ذخیره به عنوان") },
                                onClick = {
                                    menuOpen = false
                                    val name = (title.ifBlank { "سند" }) + ".txt"
                                    saveLauncher.launch(name)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("اشتراک‌گذاری") },
                                onClick = {
                                    menuOpen = false
                                    shareText(context, title, body.text, "text/plain")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("پرش به خط…") },
                                onClick = {
                                    menuOpen = false
                                    goToLineOpen = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("مقایسه با نسخه قبل") },
                                onClick = {
                                    menuOpen = false
                                    diffOpen = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("پشتیبان‌گیری") },
                                onClick = {
                                    menuOpen = false
                                    shareText(context, "matnnegar-backup.json", store.backupJson(), "application/json")
                                }
                            )
                        }
                    }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().nestedScroll(editorScrollConnection)) {
            if (!focusMode && !imeVisible && !chromeCollapsed) {
                TabRow(selectedTabIndex = tab.coerceIn(0, 1)) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("ویرایشگر") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("پیش‌نمایش") })
                }
            }

            if (findOpen && tab == 0) {
                FindReplaceBar(
                    find = find,
                    onChange = { find = it },
                    matches = computeMatches(body.text, find.query, find.regex, find.matchCase, find.wholeWord).size,
                    onPrev = {
                        val m = computeMatches(body.text, find.query, find.regex, find.matchCase, find.wholeWord)
                        applyFindMatch(m, find.activeIndex - 1)
                    },
                    onNext = {
                        val m = computeMatches(body.text, find.query, find.regex, find.matchCase, find.wholeWord)
                        applyFindMatch(m, find.activeIndex + 1)
                    },
                    onReplaceOne = {
                        val m = computeMatches(body.text, find.query, find.regex, find.matchCase, find.wholeWord)
                        if (m.isNotEmpty() && find.activeIndex in m.indices) {
                            val r = m[find.activeIndex]
                            snapshot()
                            val replacement = if (find.regex) {
                                runCatching {
                                    Regex(find.query, if (find.matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
                                        .replace(body.text.substring(r.first, r.last + 1), find.replacement)
                                }.getOrDefault(find.replacement)
                            } else find.replacement
                            val newText = body.text.substring(0, r.first) + replacement + body.text.substring(r.last + 1)
                            body = TextFieldValue(newText, TextRange(r.first + replacement.length))
                        }
                    },
                    onReplaceAll = {
                        val m = computeMatches(body.text, find.query, find.regex, find.matchCase, find.wholeWord)
                        if (m.isNotEmpty()) {
                            snapshot()
                            val newText = if (find.regex) {
                                runCatching {
                                    Regex(find.query, if (find.matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
                                        .replace(body.text, find.replacement)
                                }.getOrDefault(body.text)
                            } else {
                                val sb = StringBuilder()
                                var last = 0
                                for (r in m) {
                                    sb.append(body.text, last, r.first)
                                    sb.append(find.replacement)
                                    last = r.last + 1
                                }
                                sb.append(body.text, last, body.text.length)
                                sb.toString()
                            }
                            body = TextFieldValue(newText, TextRange.Zero)
                            scope.launch { snackbarHost.showSnackbar("${m.size} جایگزین شد") }
                        }
                    },
                    onClose = { findOpen = false }
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (if (focusMode) 0 else tab) {
                    0 -> EditorTab(
                        title = title,
                        onTitle = { snapshot(); title = it },
                        body = body,
                        onBody = {
                            if (it.text != body.text) snapshot()
                            body = it
                        },
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        onUndo = ::undo,
                        onRedo = ::redo,
                        focusMode = focusMode,
                        onToggleFocusMode = { focusMode = !focusMode },
                        codeRanges = parsed.allBoxes.filter { it.isCode }.map { it.startOffset to it.endOffset },
                        addMenuOpen = addMenuOpen,
                        onAddMenuOpen = { addMenuOpen = it },
                        onInsert = { insertAtCursor(it) },
                        showLineNumbers = showLineNumbers,
                        imeVisible = imeVisible,
                        chromeCollapsed = chromeCollapsed
                    )
                    1 -> PreviewTab(
                        source = body.text,
                        highlight = if (highlight?.docId == docId) highlight else null,
                        pendingJump = pendingPreviewJump,
                        collapsedIds = collapsed,
                        onToggleCollapse = { id ->
                            val next = if (id in collapsed) collapsed - id else collapsed + id
                            collapsed = next
                            store.saveCollapsedBoxIds(docId, next)
                        },
                        onJumpConsumed = {
                            pendingPreviewJump = false
                            onClearHighlight()
                        },
                        onJumpToEditor = { s, e -> jumpToOffset(s, e) }
                    )
                }
            }

            if (!focusMode && !imeVisible && !chromeCollapsed) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("خط: $lineCount", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text("کاراکتر: ${body.text.length}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text("جعبه: ${parsed.allBoxes.size}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text("عمق: $maxDepth", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text("جدول: $allTables", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(10.dp))
                    Text("پیوند: $allLinks", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    if (parsed.errors.isNotEmpty()) {
                        Text(
                            "خطا: ${parsed.errors.size}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (goToLineOpen) {
        var lineStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { goToLineOpen = false },
            title = { Text("پرش به خط") },
            text = {
                OutlinedTextField(
                    value = lineStr,
                    onValueChange = { lineStr = it.filter { c -> c.isDigit() } },
                    label = { Text("شماره خط") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val ln = lineStr.toIntOrNull() ?: 0
                    if (ln < 1 || ln > lineCount) {
                        scope.launch { snackbarHost.showSnackbar("خط وجود ندارد") }
                    } else {
                        var offset = 0
                        var cur = 1
                        while (cur < ln && offset < body.text.length) {
                            if (body.text[offset] == '\n') cur++
                            offset++
                        }
                        body = TextFieldValue(body.text, TextRange(offset))
                        tab = 0
                    }
                    goToLineOpen = false
                }) { Text("برو") }
            },
            dismissButton = {
                TextButton(onClick = { goToLineOpen = false }) { Text("لغو") }
            }
        )
    }

    if (diffOpen) {
        val revs = remember { store.revisions(docId) }
        val prev = revs.drop(1).firstOrNull()
        AlertDialog(
            onDismissRequest = { diffOpen = false },
            title = { Text("مقایسه با نسخه قبل") },
            text = {
                if (prev == null) Text("نسخه قبلی موجود نیست")
                else {
                    val diffLines = simpleDiff(prev.body, body.text)
                    LazyColumn(Modifier.heightIn(max = 400.dp)) {
                        items(diffLines) { line ->
                            val color = when {
                                line.startsWith("+") -> Color(0xFF2E7D32)
                                line.startsWith("-") -> Color(0xFFC62828)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(line, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = color)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { diffOpen = false }) { Text("بستن") } }
        )
    }
}

@Composable
private fun FindReplaceBar(
    find: FindState,
    onChange: (FindState) -> Unit,
    matches: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = find.query,
                    onValueChange = { onChange(find.copy(query = it)) },
                    placeholder = { Text("جست‌وجو…") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(Modifier.width(4.dp))
                Text("$matches", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onPrev) { Icon(Icons.Default.KeyboardArrowUp, "قبلی") }
                IconButton(onClick = onNext) { Icon(Icons.Default.KeyboardArrowDown, "بعدی") }
                IconButton(onClick = onClose) { Icon(Icons.Default.Close, "بستن") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                OutlinedTextField(
                    value = find.replacement,
                    onValueChange = { onChange(find.copy(replacement = it)) },
                    placeholder = { Text("جایگزین…") },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onReplaceOne) { Text("جایگزین") }
                TextButton(onClick = onReplaceAll) { Text("همه") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = find.matchCase, onClick = { onChange(find.copy(matchCase = !find.matchCase)) }, label = { Text("بزرگی/کوچکی", fontSize = 10.sp) })
                Spacer(Modifier.width(4.dp))
                FilterChip(selected = find.regex, onClick = { onChange(find.copy(regex = !find.regex)) }, label = { Text("Regex", fontSize = 10.sp) })
                Spacer(Modifier.width(4.dp))
                FilterChip(selected = find.wholeWord, onClick = { onChange(find.copy(wholeWord = !find.wholeWord)) }, label = { Text("کلمه کامل", fontSize = 10.sp) })
            }
        }
    }
}

@Composable
private fun EditorTab(
    title: String,
    onTitle: (String) -> Unit,
    body: TextFieldValue,
    onBody: (TextFieldValue) -> Unit,
    fontSize: Float,
    lineHeight: Float,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    focusMode: Boolean,
    onToggleFocusMode: () -> Unit,
    codeRanges: List<Pair<Int, Int>>,
    addMenuOpen: Boolean,
    onAddMenuOpen: (Boolean) -> Unit,
    onInsert: (String) -> Unit,
    showLineNumbers: Boolean,
    imeVisible: Boolean,
    chromeCollapsed: Boolean
) {
    var editorTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val editorVisualTransformation = remember(codeRanges, showLineNumbers, imeVisible) {
        SyntaxLtrTransformation(
            codeRanges = codeRanges,
            showLineNumbers = showLineNumbers,
            trailingBlankLines = if (imeVisible) 9 else 0
        )
    }
    val editorOffsetMapping = remember(body.text, editorVisualTransformation) {
        editorVisualTransformation.filter(AnnotatedString(body.text)).offsetMapping
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (!focusMode && !imeVisible && !chromeCollapsed) {
            OutlinedTextField(
                value = title,
                onValueChange = onTitle,
                label = { Text("عنوان سند") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (!imeVisible && !focusMode) {
                TextButton(onClick = onUndo, enabled = canUndo) {
                    Icon(Icons.Default.Undo, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("واگرد", fontSize = 12.sp)
                }
                TextButton(onClick = onRedo, enabled = canRedo) {
                    Icon(Icons.Default.Redo, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ازنو", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            Box {
                    IconButton(onClick = { onAddMenuOpen(true) }) {
                        Icon(Icons.Default.Add, "درج")
                    }
                    DropdownMenu(
                        expanded = addMenuOpen,
                        onDismissRequest = { onAddMenuOpen(false) }
                    ) {
                        DropdownMenuItem(
                            text = { Text("جعبه خالی") },
                            onClick = { onAddMenuOpen(false); onInsert("\"\"\"[عنوان]\n\n\"\"\"\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("جعبه کد Python") },
                            onClick = { onAddMenuOpen(false); onInsert("\"\"\"[python]\n\n\"\"\"\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("پیام کاربر") },
                            onClick = { onAddMenuOpen(false); onInsert("[کاربر]\n\n[/کاربر]\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("پیام برنامه") },
                            onClick = { onAddMenuOpen(false); onInsert("[برنامه]\n\n[/برنامه]\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("پیوند") },
                            onClick = { onAddMenuOpen(false); onInsert("پیوند[متن](https://)\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("یال درختی") },
                            onClick = { onAddMenuOpen(false); onInsert("A --> B\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("جدول خالی") },
                            onClick = { onAddMenuOpen(false); onInsert("| ستون ۱ | ستون ۲ |\n----\n|        |        |\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("خط جداکننده") },
                            onClick = { onAddMenuOpen(false); onInsert("----\n") }
                        )
                        DropdownMenuItem(
                            text = { Text("سرتیتر #") },
                            onClick = { onAddMenuOpen(false); onInsert("# عنوان\n") }
                        )
                    }
            }
            TextButton(onClick = onToggleFocusMode) {
                Icon(if (focusMode) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, null, Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (focusMode) "خروج" else "تمرکز", fontSize = 12.sp)
            }
        }
        BasicTextField(
            value = body,
            onValueChange = onBody,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .fillMaxWidth()
                .imePadding()
                .then(
                    rememberMultiStageTextSelectionModifier(
                        body = body,
                        onBody = onBody,
                        textLayout = editorTextLayout,
                        offsetMapping = editorOffsetMapping
                    )
                ),
            onTextLayout = { editorTextLayout = it },
            visualTransformation = editorVisualTransformation,
            textStyle = LocalTextStyle.current.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = fontSize.sp,
                lineHeight = (fontSize * lineHeight).sp
            )
        )
    }
}

@Composable
private fun rememberMultiStageTextSelectionModifier(
    body: TextFieldValue,
    onBody: (TextFieldValue) -> Unit,
    textLayout: TextLayoutResult?,
    offsetMapping: OffsetMapping
): Modifier {
    val latestBody by rememberUpdatedState(body)
    val latestOnBody by rememberUpdatedState(onBody)
    val latestTextLayout by rememberUpdatedState(textLayout)
    val latestOffsetMapping by rememberUpdatedState(offsetMapping)

    return Modifier.pointerInput(body.text) {
        var tapCount = 0
        var lastTapTime = 0L
        var lastTapPosition = Offset.Zero
        var lastTapOffset = 0
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            val nowAtDown = SystemClock.uptimeMillis()
            val isSecondTapCandidate =
                tapCount == 1 &&
                nowAtDown - lastTapTime <= viewConfiguration.doubleTapTimeoutMillis &&
                (down.position - lastTapPosition).getDistance() <= viewConfiguration.touchSlop
            val anchorWord = if (isSecondTapCandidate) {
                wordRangeAt(latestBody.text, lastTapOffset)
            } else null
            var dragSelectionActive = false
            var movedBeyondSlop = false
            var released = false
            var releasePosition = down.position
            var releaseChange: PointerInputChange? = null

            while (!released) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val distance = (change.position - down.position).getDistance()
                if (distance > viewConfiguration.touchSlop) {
                    movedBeyondSlop = true
                    if (anchorWord != null) dragSelectionActive = true
                }
                if (dragSelectionActive) {
                    val text = latestBody.text
                    val layout = latestTextLayout
                    if (layout != null && text.isNotEmpty()) {
                        val transformed = layout.getOffsetForPosition(change.position)
                        val offset = latestOffsetMapping.transformedToOriginal(
                            transformed
                        ).coerceIn(0, text.length)
                        val anchor = if (offset < lastTapOffset) {
                            anchorWord!!.end
                        } else {
                            anchorWord!!.start
                        }
                        val targetWord = wordRangeAt(text, offset)
                        val target = if (offset < lastTapOffset) {
                            targetWord.start
                        } else {
                            targetWord.end
                        }
                        latestOnBody(
                            latestBody.copy(
                                selection = TextRange(
                                    minOf(anchor, target),
                                    maxOf(anchor, target)
                                )
                            )
                        )
                    }
                    change.consume()
                }
                if (change.changedToUpIgnoreConsumed()) {
                    releasePosition = change.position
                    releaseChange = change
                    released = true
                }
            }

            if (dragSelectionActive) {
                tapCount = 0
            } else if (!movedBeyondSlop && released) {
                val now = SystemClock.uptimeMillis()
                val closeToPrevious =
                    (down.position - lastTapPosition).getDistance() <= viewConfiguration.touchSlop
                tapCount = if (
                    now - lastTapTime <= viewConfiguration.doubleTapTimeoutMillis &&
                    closeToPrevious
                ) tapCount + 1 else 1
                val layout = latestTextLayout
                val offset = if (layout != null) {
                    latestOffsetMapping.transformedToOriginal(
                        layout.getOffsetForPosition(releasePosition)
                    ).coerceIn(0, latestBody.text.length)
                } else latestBody.selection.start.coerceIn(0, latestBody.text.length)
                lastTapTime = now
                lastTapPosition = down.position
                lastTapOffset = offset
                when (tapCount) {
                    3 -> {
                        releaseChange?.consume()
                        val text = latestBody.text
                        val lineStart = text.lastIndexOf('\n', offset - 1) + 1
                        val nextBreak = text.indexOf('\n', offset)
                        val lineEnd = if (nextBreak >= 0) nextBreak else text.length
                        latestOnBody(
                            latestBody.copy(
                                selection = TextRange(lineStart, lineEnd)
                            )
                        )
                    }
                    4 -> {
                        releaseChange?.consume()
                        latestOnBody(
                            latestBody.copy(
                                selection = TextRange(0, latestBody.text.length)
                            )
                        )
                        tapCount = 0
                    }
                }
            } else {
                tapCount = 0
            }
        }
    }
}

private fun wordRangeAt(text: String, offset: Int): TextRange {
    if (text.isEmpty()) return TextRange.Zero
    val probe = offset.coerceIn(0, text.length - 1)
    val iterator = BreakIterator.getWordInstance(Locale.ROOT)
    iterator.setText(text)
    var start = iterator.preceding((probe + 1).coerceAtMost(text.length))
    if (start == BreakIterator.DONE) start = 0
    var end = iterator.following(probe)
    if (end == BreakIterator.DONE) end = text.length
    if (start >= end) return TextRange(probe, (probe + 1).coerceAtMost(text.length))
    return TextRange(start, end)
}

private fun isRtlLine(line: String): Boolean {
    for (c in line) {
        if (c.isWhitespace()) continue
        when (Character.getDirectionality(c)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE -> return true
            Character.DIRECTIONALITY_LEFT_TO_RIGHT,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE -> return false
        }
    }
    return false
}

private class SyntaxLtrTransformation(
    private val codeRanges: List<Pair<Int, Int>>,
    private val showLineNumbers: Boolean = false,
    private val trailingBlankLines: Int = 0
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val sb = StringBuilder()
        val map = IntArray(raw.length + 1)
        val digits = (raw.count { it == '\n' } + 1).toString().length
        var lineStart = 0
        var lineNo = 1
        while (true) {
            val nl = raw.indexOf('\n', lineStart)
            val lineEnd = if (nl == -1) raw.length else nl
            val line = raw.substring(lineStart, lineEnd)
            val inCode = codeRanges.any { lineStart >= it.first && lineEnd <= it.second }
            val rtl = if (inCode) false else isRtlLine(line)
            val number = lineNo.toString().padStart(digits, ' ')
            val transStart: Int
            if (rtl) {
                sb.append('\u202B')
                if (showLineNumbers) sb.append(number).append(" │ ")
                transStart = sb.length
                sb.append(line)
                sb.append('\u202C')
            } else {
                sb.append('\u202A')
                transStart = sb.length
                sb.append(line)
                sb.append('\u202C')
                if (showLineNumbers) sb.append('\u200F').append(" │ ").append(number)
            }
            for (k in lineStart..lineEnd) map[k] = transStart + (k - lineStart)
            if (nl == -1) break
            sb.append('\n')
            lineStart = nl + 1
            lineNo++
        }
        repeat(trailingBlankLines.coerceIn(0, 20)) { sb.append('\n') }
        val transformed = AnnotatedString(sb.toString())
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                map[offset.coerceIn(0, raw.length)]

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
    data class Plain(val text: String, val start: Int, val end: Int) : PreviewBlock()
    data class BoxBlock(val box: ParsedBox) : PreviewBlock()
    data class MessageBlock(val msg: ParsedMessage) : PreviewBlock()
    data class TreeBlock(val edges: List<Pair<String, String>>, val start: Int, val end: Int) : PreviewBlock()
    data class Heading(val level: Int, val text: String, val start: Int, val end: Int) : PreviewBlock()
    data class Divider(val start: Int, val end: Int) : PreviewBlock()
    data class Link(val link: ParsedLink) : PreviewBlock()
    data class Table(val table: ParsedTable) : PreviewBlock()
}

private fun scanTreeEdges(source: String, codeRanges: List<Pair<Int, Int>>): List<TreeEdge> {
        val regex = Regex("""^\s*(.+?)\s*(?:-->|>)\s*(.+?)\s*$""")
    val result = mutableListOf<TreeEdge>()
    var pos = 0
    while (pos <= source.length) {
        val nl = source.indexOf('\n', pos)
        val lineEnd = if (nl == -1) source.length else nl
        if (codeRanges.none { pos >= it.first && lineEnd <= it.second }) {
            val line = source.substring(pos, lineEnd)
            val m = regex.matchEntire(line)
            if (m != null) {
                val from = m.groupValues[1].trim()
                val to = m.groupValues[2].trim()
                if (from.isNotEmpty() && to.isNotEmpty()) result.add(TreeEdge(pos, lineEnd, from, to))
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
        val insideBox = parsed.boxes.any { msg.startOffset >= it.startOffset && msg.endOffset <= it.endOffset }
        if (!insideBox) events.add(msg.startOffset to PreviewBlock.MessageBlock(msg))
    }
    treeBlocks.forEach { tb ->
        val insideBox = parsed.boxes.any { tb.start >= it.startOffset && tb.end <= it.endOffset }
        if (!insideBox) events.add(tb.start to PreviewBlock.TreeBlock(tb.edges, tb.start, tb.end))
    }
    parsed.dividers.forEach { d ->
        val insideBox = parsed.boxes.any { d.start >= it.startOffset && d.end <= it.endOffset }
        if (!insideBox) events.add(d.start to PreviewBlock.Divider(d.start, d.end))
    }
    parsed.tables.forEach { t ->
        val insideBox = parsed.boxes.any { t.start >= it.startOffset && t.end <= it.endOffset }
        if (!insideBox) events.add(t.start to PreviewBlock.Table(t))
    }
    parsed.links.forEach { l ->
        val insideBox = parsed.boxes.any { l.start >= it.startOffset && l.end <= it.endOffset }
        if (!insideBox) events.add(l.start to PreviewBlock.Link(l))
    }
    events.sortBy { it.first }

    val result = mutableListOf<PreviewBlock>()
    var pos = 0
    events.forEach { (start0, block) ->
        val start = start0.coerceIn(pos, source.length)
        if (start > pos) result.add(PreviewBlock.Plain(source.substring(pos, start), pos, start))
        result.add(block)
        val end = when (block) {
            is PreviewBlock.BoxBlock -> block.box.endOffset
            is PreviewBlock.MessageBlock -> block.msg.endOffset
            is PreviewBlock.TreeBlock -> block.end
            is PreviewBlock.Divider -> block.end
            is PreviewBlock.Link -> block.link.end
            is PreviewBlock.Table -> block.table.end
            is PreviewBlock.Heading -> block.end
            else -> start
        }
        pos = maxOf(pos, end.coerceIn(0, source.length))
    }
    if (pos < source.length) result.add(PreviewBlock.Plain(source.substring(pos), pos, source.length))
    return result
}

private fun buildBoxParts(
    box: ParsedBox,
    source: String,
    allMessages: List<ParsedMessage>,
    allLinks: List<ParsedLink>,
    treeBlocks: List<TreeBlockSpan>,
    dividers: List<ParsedDivider>,
    tables: List<ParsedTable>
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
            val inChild = box.children.any { msg.startOffset >= it.startOffset && msg.endOffset <= it.endOffset }
            if (!inChild) events.add(msg.startOffset to PreviewBlock.MessageBlock(msg))
        }
    }
    treeBlocks.forEach { tb ->
        if (tb.start >= start && tb.end <= end) {
            val inChild = box.children.any { tb.start >= it.startOffset && tb.end <= it.endOffset }
            if (!inChild) events.add(tb.start to PreviewBlock.TreeBlock(tb.edges, tb.start, tb.end))
        }
    }
    dividers.forEach { d ->
        if (d.start >= start && d.end <= end) {
            val inChild = box.children.any { d.start >= it.startOffset && d.end <= it.endOffset }
            if (!inChild) events.add(d.start to PreviewBlock.Divider(d.start, d.end))
        }
    }
    tables.forEach { t ->
        if (t.start >= start && t.end <= end) {
            val inChild = box.children.any { t.start >= it.startOffset && t.end <= it.endOffset }
            if (!inChild) events.add(t.start to PreviewBlock.Table(t))
        }
    }
    allLinks.forEach { l ->
        if (l.start >= start && l.end <= end) {
            val inChild = box.children.any { l.start >= it.startOffset && l.end <= it.endOffset }
            if (!inChild) events.add(l.start to PreviewBlock.Link(l))
        }
    }
    events.sortWith(compareBy<Pair<Int, PreviewBlock>> { if (it.second is PreviewBlock.TreeBlock) 0 else 1 }.thenBy { it.first })

    val result = mutableListOf<PreviewBlock>()
    var pos = start
    events.forEach { (s0, block) ->
        val s = s0.coerceIn(pos, end)
        if (s > pos) result.add(PreviewBlock.Plain(source.substring(pos, s), pos, s))
        result.add(block)
        val blockEnd = when (block) {
            is PreviewBlock.BoxBlock -> block.box.endOffset
            is PreviewBlock.MessageBlock -> block.msg.endOffset
            is PreviewBlock.TreeBlock -> block.end
            is PreviewBlock.Divider -> block.end
            is PreviewBlock.Link -> block.link.end
            is PreviewBlock.Table -> block.table.end
            is PreviewBlock.Heading -> block.end
            else -> s
        }
        pos = maxOf(pos, blockEnd.coerceIn(0, end))
    }
    if (pos < end) result.add(PreviewBlock.Plain(source.substring(pos, end), pos, end))
    return result
}

@Composable
private fun PreviewTab(
    source: String,
    highlight: SelectionHighlight?,
    pendingJump: Boolean,
    collapsedIds: Set<String>,
    onToggleCollapse: (String) -> Unit,
    onJumpConsumed: () -> Unit,
    onJumpToEditor: (Int, Int) -> Unit
) {
    val parsed = remember(source) { TextParser.parse(source) }
    val codeRanges = remember(parsed) { parsed.allBoxes.filter { it.isCode }.map { it.startOffset to it.endOffset } }
    val treeBlocks = remember(source, codeRanges) { groupTreeBlocks(scanTreeEdges(source, codeRanges), source) }
    val blocks = remember(source, parsed, treeBlocks) {
        buildPreviewBlocks(source, parsed, treeBlocks)
    }

    val listState = rememberLazyListState()

    LaunchedEffect(pendingJump, highlight, blocks) {
        if (pendingJump && highlight != null) {
            val idx = blocks.indexOfFirst { b ->
                when (b) {
                    is PreviewBlock.BoxBlock -> highlight.start <= b.box.startOffset && highlight.end >= b.box.startOffset
                    is PreviewBlock.MessageBlock -> highlight.start <= b.msg.endOffset && highlight.end >= b.msg.startOffset
                    is PreviewBlock.TreeBlock -> highlight.start <= b.end && highlight.end >= b.start
                    is PreviewBlock.Plain -> highlight.start <= b.end && highlight.end >= b.start
                    is PreviewBlock.Heading -> highlight.start <= b.end && highlight.end >= b.start
                    is PreviewBlock.Divider -> highlight.start <= b.end && highlight.end >= b.start
                    is PreviewBlock.Link -> highlight.start <= b.link.end && highlight.end >= b.link.start
                    is PreviewBlock.Table -> highlight.start <= b.table.end && highlight.end >= b.table.start
                }
            }
            if (idx >= 0) listState.animateScrollToItem(idx)
            onJumpConsumed()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(12.dp),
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

        items(blocks) { block ->
            when (block) {
                is PreviewBlock.Plain -> {
                    val text = block.text.trim('\n', ' ', '\t')
                    if (text.isNotBlank()) {
                        Column(Modifier.fillMaxWidth()) {
                            var offset = block.start
                            for (line in block.text.split("\n")) {
                                val h = parseHeading(line, offset)
                                if (h != null) {
                                    DirectionalLine(
                                        line = h.text,
                                        highlight = highlight,
                                        lineStart = offset,
                                        fontSize = headingFontSizeSp(h.level),
                                        fontWeight = headingFontWeight(h.level),
                                        onClick = { onJumpToEditor(offset, offset + line.length) }
                                    )
                                } else if (line.isNotBlank()) {
                                    DirectionalLine(
                                        line = line,
                                        highlight = highlight,
                                        lineStart = offset,
                                        fontSize = 14,
                                        fontWeight = FontWeight.Normal
                                    )
                                }
                                offset += line.length + 1
                            }
                        }
                    }
                }

                is PreviewBlock.Heading -> {
                    DirectionalLine(
                        line = block.text,
                        highlight = highlight,
                        lineStart = block.start,
                        fontSize = headingFontSizeSp(block.level),
                        fontWeight = headingFontWeight(block.level),
                        onClick = { onJumpToEditor(block.start, block.end) }
                    )
                }

                is PreviewBlock.Divider -> {
                    HorizontalDivider(
                        Modifier.padding(vertical = 8.dp).clickable { onJumpToEditor(block.start, block.end) },
                        color = if (highlight != null && highlight.start <= block.end && highlight.end >= block.start)
                            MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is PreviewBlock.Link -> {
                    LinkView(
                        link = block.link,
                        highlight = highlight,
                        onJump = { onJumpToEditor(block.link.start, block.link.end) }
                    )
                }

                is PreviewBlock.Table -> {
                    TableView(
                        table = block.table,
                        highlight = highlight,
                        onJumpToEditor = onJumpToEditor
                    )
                }

                is PreviewBlock.BoxBlock -> {
                    BoxView(
                        box = block.box,
                        source = source,
                        messages = parsed.messages,
                        links = parsed.links,
                        treeBlocks = treeBlocks,
                        dividers = parsed.dividers,
                        tables = parsed.tables,
                        indent = 0,
                        highlight = highlight,
                        collapsed = collapsedIds,
                        onToggleCollapse = onToggleCollapse,
                        onJumpToEditor = onJumpToEditor
                    )
                }

                is PreviewBlock.MessageBlock -> {
                    val isHighlighted = highlight != null &&
                        highlight.start <= block.msg.startOffset &&
                        highlight.end >= block.msg.startOffset
                    val msg = block.msg
                    if (msg.role == "user") {
                        UserBubble(
                            content = msg.content.trim(),
                            highlighted = isHighlighted,
                            onClick = { onJumpToEditor(msg.startOffset, msg.endOffset) }
                        )
                    } else {
                        ProgramMessage(
                            content = msg.content.trim(),
                            highlighted = isHighlighted,
                            onClick = { onJumpToEditor(msg.startOffset, msg.endOffset) }
                        )
                    }
                }

                is PreviewBlock.TreeBlock -> {
                    TreeBlockView(
                        edges = block.edges,
                        highlight = highlight,
                        spanStart = block.start,
                        spanEnd = block.end,
                        onJumpToEditor = onJumpToEditor
                    )
                }
            }
        }
    }
}

private fun isLtrLine(value: String): Boolean {
    for (character in value) {
        when (Character.getDirectionality(character)) {
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return true
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return false
        }
    }
    return false
}

@Composable
private fun DirectionalLine(
    line: String,
    highlight: SelectionHighlight?,
    lineStart: Int,
    fontSize: Int = 14,
    fontWeight: FontWeight = FontWeight.Normal,
    onClick: (() -> Unit)? = null
) {
    val ltr = isLtrLine(line)
    val dir = if (ltr) LayoutDirection.Ltr else LayoutDirection.Rtl

    val annotated = remember(line, highlight, lineStart) {
        buildAnnotatedString {
            append(line)
            if (highlight != null) {
                val hs = highlight.start - lineStart
                val he = highlight.end - lineStart
                val s = hs.coerceIn(0, line.length)
                val e = he.coerceIn(s, line.length)
                if (e > s) addStyle(SpanStyle(background = Color(0x558AA4FF)), s, e)
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        val mod = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
        Text(
            text = annotated,
            modifier = mod,
            style = LocalTextStyle.current.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = fontSize.sp,
                fontWeight = fontWeight
            ),
            textAlign = TextAlign.Start
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LinkView(
    link: ParsedLink,
    highlight: SelectionHighlight?,
    onJump: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isHighlighted = highlight != null && highlight.start <= link.end && highlight.end >= link.start

    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🌐", fontSize = 14.sp)
        Spacer(Modifier.width(4.dp))
        Text(
            text = link.displayText,
            color = MaterialTheme.colorScheme.primary,
            textDecoration = TextDecoration.Underline,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .combinedClickable(
                    onClick = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    },
                    onLongClick = {
                        scope.launch { snackbarHost.showSnackbar(link.url) }
                    }
                )
        )
        Spacer(Modifier.width(6.dp))
        IconButton(onClick = onJump, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.OpenInNew, "پرش به متن", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(
            onClick = { clipboard.setText(AnnotatedString(link.url)) },
            modifier = Modifier.size(28.dp)
        ) {
            Icon(Icons.Default.ContentCopy, "کپی آدرس", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TableView(
    table: ParsedTable,
    highlight: SelectionHighlight?,
    onJumpToEditor: (Int, Int) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copyMenu by remember { mutableStateOf(false) }
    val columnCount = remember(table) {
        maxOf(table.header.size, table.rows.maxOfOrNull { it.cells.size } ?: 0)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columnWeights = remember(table, columnCount) {
            (0 until columnCount).map { index ->
                table.columnWeights.getOrNull(index)?.toFloat()
                    ?: maxOf(
                        10,
                        table.header.getOrNull(index)?.text?.length ?: 0,
                        table.rows.maxOfOrNull { it.cells.getOrNull(index)?.text?.length ?: 0 } ?: 0
                    ).coerceAtMost(36).toFloat()
            }
        }
        val totalWeight = columnWeights.sum().coerceAtLeast(1f)
        val tableWidth = maxOf(maxWidth, 116.dp * columnCount)
        val widths = columnWeights.map { tableWidth * (it / totalWeight) }
        Box {
            Column(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .combinedClickable(
                        onClick = { onJumpToEditor(table.start, table.end) },
                        onLongClick = { copyMenu = true }
                    )
            ) {
                Column(Modifier.width(tableWidth)) {
                    Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until columnCount) {
                            val cell = table.header.getOrNull(c)
                            if (cell != null) {
                                TableCell(cell, true, highlight, onJumpToEditor, Modifier.width(widths[c]))
                            } else {
                                Spacer(Modifier.width(widths[c]).height(36.dp))
                            }
                        }
                    }
                    table.rows.forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            for (c in 0 until columnCount) {
                                val cell = row.cells.getOrNull(c)
                                if (cell != null) {
                                    TableCell(cell, false, highlight, onJumpToEditor, Modifier.width(widths[c]))
                                } else {
                                    Spacer(Modifier.width(widths[c]).height(36.dp))
                                }
                            }
                        }
                    }
                }
            }
            DropdownMenu(expanded = copyMenu, onDismissRequest = { copyMenu = false }) {
                DropdownMenuItem(
                    text = { Text("کپی جدول") },
                    onClick = {
                        copyMenu = false
                        clipboard.setText(AnnotatedString(tableToText(table)))
                    }
                )
            }
        }
    }
}

@Composable
private fun TableCell(
    cell: ParsedTableCell,
    header: Boolean,
    highlight: SelectionHighlight?,
    onJumpToEditor: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isHighlighted = highlight != null &&
        highlight.start <= cell.end && highlight.end >= cell.start
    Surface(
        modifier = modifier,
        color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer
        else if (header) MaterialTheme.colorScheme.surfaceVariant
        else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
        )
    ) {
        Text(
            text = cell.text.ifBlank { " " },
            modifier = Modifier
                .padding(horizontal = 10.dp, vertical = 7.dp)
                .clickable { onJumpToEditor(cell.start, cell.end) },
            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
            fontSize = 13.sp,
            softWrap = true
        )
    }
}

private fun tableToText(table: ParsedTable): String {
    val sb = StringBuilder()
    sb.append("| ").append(table.header.mapIndexed { index, cell ->
        val weight = table.columnWeights.getOrNull(index)
        (if (weight != null) "<$weight> " else "") + cell.text
    }.joinToString(" | ")).append(" |\n")
    sb.append("----\n")
    table.rows.forEach { row ->
        sb.append("| ").append(row.cells.joinToString(" | ") { it.text }).append(" |\n")
    }
    return sb.toString()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoxView(
    box: ParsedBox,
    source: String,
    messages: List<ParsedMessage>,
    links: List<ParsedLink>,
    treeBlocks: List<TreeBlockSpan>,
    dividers: List<ParsedDivider>,
    tables: List<ParsedTable>,
    indent: Int,
    highlight: SelectionHighlight?,
    collapsed: Set<String>,
    onToggleCollapse: (String) -> Unit,
    onJumpToEditor: (Int, Int) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copyMenu by remember { mutableStateOf(false) }

    val isHighlighted = highlight != null &&
        highlight.start <= box.startOffset &&
        highlight.end >= box.startOffset

    val isCollapsed = box.id in collapsed

    val codeSpec = if (box.isCode) Languages.lookup(box.title) else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (indent * 12).dp, top = 4.dp, bottom = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer
            else if (box.isCode) MaterialTheme.colorScheme.surface
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(10.dp).fillMaxWidth()) {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onJumpToEditor(box.startOffset, box.endOffset) },
                            onLongClick = { copyMenu = true }
                        )
                ) {
                    if (box.children.isNotEmpty() || box.rawBody.isNotBlank()) {
                        Text(
                            if (isCollapsed) "▸" else "▾",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { onToggleCollapse(box.id) }
                                .padding(end = 6.dp)
                        )
                    }
                    Text(
                        box.title ?: "(بدون عنوان)",
                        fontWeight = if (indent == 0) FontWeight.Bold else FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { copyMenu = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, "کپی جعبه", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                DropdownMenu(expanded = copyMenu, onDismissRequest = { copyMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("کپی بدنه") },
                        onClick = {
                            copyMenu = false
                            clipboard.setText(AnnotatedString(box.rawBody))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("کپی با عنوان") },
                        onClick = {
                            copyMenu = false
                            val title = box.title ?: ""
                            clipboard.setText(AnnotatedString("\"\"\"[$title]\n${box.rawBody}\n\"\"\""))
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("کپی کل جعبه") },
                        onClick = {
                            copyMenu = false
                            val full = source.substring(
                                box.startOffset.coerceIn(0, source.length),
                                box.endOffset.coerceIn(0, source.length)
                            )
                            clipboard.setText(AnnotatedString(full))
                        }
                    )
                }
            }

            if (!isCollapsed) {
                Spacer(Modifier.height(4.dp))
                if (box.isCode) {
                    CodeBlock(
                        code = box.rawBody.trimStart('\n'),
                        spec = codeSpec,
                        onJump = { onJumpToEditor(box.startOffset, box.endOffset) }
                    )
                } else {
                    val parts = buildBoxParts(box, source, messages, links, treeBlocks, dividers, tables)
                    for (part in parts) {
                        when (part) {
                            is PreviewBlock.Plain -> {
                                val text = part.text.trim('\n', ' ', '\t')
                                if (text.isNotBlank()) {
                                    var offset = part.start
                                    for (line in part.text.split("\n")) {
                                        if (line.isNotBlank()) {
                                            val h = parseHeading(line, offset)
                                            if (h != null) {
                                                DirectionalLine(
                                                    line = h.text,
                                                    highlight = highlight,
                                                    lineStart = offset,
                                                    fontSize = headingFontSizeSp(h.level),
                                                    fontWeight = headingFontWeight(h.level),
                                                    onClick = { onJumpToEditor(offset, offset + line.length) }
                                                )
                                            } else {
                                                DirectionalLine(
                                                    line = line,
                                                    highlight = highlight,
                                                    lineStart = offset,
                                                    fontSize = 14,
                                                    fontWeight = FontWeight.Normal
                                                )
                                            }
                                        }
                                        offset += line.length + 1
                                    }
                                }
                            }

                            is PreviewBlock.BoxBlock -> {
                                BoxView(
                                    box = part.box,
                                    source = source,
                                    messages = messages,
                                    links = links,
                                    treeBlocks = treeBlocks,
                                    dividers = dividers,
                                    tables = tables,
                                    indent = indent + 1,
                                    highlight = highlight,
                                    collapsed = collapsed,
                                    onToggleCollapse = onToggleCollapse,
                                    onJumpToEditor = onJumpToEditor
                                )
                            }

                            is PreviewBlock.MessageBlock -> {
                                val msg = part.msg
                                val msgHighlighted = highlight != null &&
                                    highlight.start <= msg.startOffset &&
                                    highlight.end >= msg.startOffset
                                if (msg.role == "user") {
                                    UserBubble(
                                        content = msg.content.trim(),
                                        highlighted = msgHighlighted,
                                        onClick = { onJumpToEditor(msg.startOffset, msg.endOffset) }
                                    )
                                } else {
                                    ProgramMessage(
                                        content = msg.content.trim(),
                                        highlighted = msgHighlighted,
                                        onClick = { onJumpToEditor(msg.startOffset, msg.endOffset) }
                                    )
                                }
                            }

                            is PreviewBlock.TreeBlock -> {
                                TreeBlockView(
                                    edges = part.edges,
                                    highlight = highlight,
                                    spanStart = part.start,
                                    spanEnd = part.end,
                                    onJumpToEditor = onJumpToEditor
                                )
                            }

                            is PreviewBlock.Divider -> {
                                HorizontalDivider(
                                    Modifier.padding(vertical = 8.dp).clickable {
                                        onJumpToEditor(part.start, part.end)
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            is PreviewBlock.Link -> {
                                val linkStart = part.link.start
                                val linkEnd = part.link.end
                                LinkView(
                                    link = part.link,
                                    highlight = highlight,
                                    onJump = { onJumpToEditor(linkStart, linkEnd) }
                                )
                            }

                            is PreviewBlock.Table -> {
                                TableView(
                                    table = part.table,
                                    highlight = highlight,
                                    onJumpToEditor = onJumpToEditor
                                )
                            }

                            is PreviewBlock.Heading -> {}
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(
    code: String,
    spec: LanguageSpec?,
    onJump: () -> Unit
) {
    val isLarge = code.length > 100_000
    val annotated = remember(code, spec, isLarge) {
        if (isLarge || spec == null) AnnotatedString(code) else colorizeCode(code, spec)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onJump)
        ) {
            if (code.isNotEmpty()) {
                Text(
                    text = annotated,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TreeBlockView(
    edges: List<Pair<String, String>>,
    highlight: SelectionHighlight?,
    spanStart: Int,
    spanEnd: Int,
    onJumpToEditor: (Int, Int) -> Unit
) {
    val roots = remember(edges) { TextParser.treeRoots(edges) }
    val clipboard = LocalClipboardManager.current
    val highlighted = highlight != null && highlight.start <= spanEnd && highlight.end >= spanStart
    var outputMode by remember(edges) { mutableIntStateOf(0) }

    val plainOutput = remember(roots) { treeToIndentedText(roots) }
    val branchOutput = remember(roots) { treeToBranchText(roots) }
    val activeOutput = if (outputMode == 0) plainOutput else branchOutput

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { outputMode = 0 }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.FormatListBulleted,
                                contentDescription = "خروجی متنی درخت",
                                tint = if (outputMode == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { outputMode = 1 }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.AccountTree,
                                contentDescription = "خروجی شاخه‌ای درخت",
                                tint = if (outputMode == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { clipboard.setText(AnnotatedString(activeOutput)) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, "کپی خروجی درخت", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(
                        "Mermaid",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = activeOutput,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            else Color.Transparent
                        )
                        .combinedClickable(
                            onClick = { onJumpToEditor(spanStart, spanEnd) },
                            onLongClick = { clipboard.setText(AnnotatedString(activeOutput)) }
                        )
                        .padding(vertical = 4.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

private fun treeToIndentedText(roots: List<TreeNode>): String = buildString {
    fun appendNode(node: TreeNode, depth: Int) {
        append(">".repeat(depth))
        if (depth > 0) append(" ")
        append(node.name)
        append('\n')
        node.children.forEach { appendNode(it, depth + 1) }
    }
    roots.forEach { appendNode(it, 0) }
}.trimEnd()

private fun treeToBranchText(roots: List<TreeNode>): String = buildString {
    fun appendNode(node: TreeNode, prefix: String, isLast: Boolean, isRoot: Boolean) {
        if (isRoot) {
            append(node.name)
            append('\n')
        } else {
            append(prefix)
            append(if (isLast) "└── " else "├── ")
            append(node.name)
            append('\n')
        }
        val childPrefix = if (isRoot) "" else prefix + if (isLast) "    " else "│   "
        node.children.forEachIndexed { index, child ->
            appendNode(child, childPrefix, index == node.children.lastIndex, false)
        }
    }
    roots.forEachIndexed { index, root ->
        if (index > 0) append('\n')
        appendNode(root, "", true, true)
    }
}.trimEnd()

@Composable
private fun UserBubble(content: String, highlighted: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.clickable(onClick = onClick)
        ) {
            Text(
                content,
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun ProgramMessage(content: String, highlighted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Start
    ) {
        Text(content, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun shareText(context: Context, subject: String, text: String, mime: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری"))
}

private fun simpleDiff(old: String, new: String): List<String> {
    val a = old.split("\n")
    val b = new.split("\n")
    val result = mutableListOf<String>()
    val max = maxOf(a.size, b.size)
    for (i in 0 until max) {
        val oa = a.getOrNull(i)
        val nb = b.getOrNull(i)
        when {
            oa == nb -> if (oa != null) result.add("  $oa")
            oa != null && nb == null -> result.add("- $oa")
            oa == null && nb != null -> result.add("+ $nb")
            else -> {
                result.add("- $oa")
                result.add("+ $nb")
            }
        }
    }
    return result
}