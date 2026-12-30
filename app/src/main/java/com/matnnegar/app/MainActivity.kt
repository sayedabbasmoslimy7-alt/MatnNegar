package com.matnnegar.app

import android.os.Bundle
import android.app.Activity
import android.content.Intent
import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import android.graphics.Typeface
import org.json.JSONArray
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import com.matnnegar.app.data.BackupManager
import com.matnnegar.app.data.DocumentEntity
import com.matnnegar.app.data.DocumentRepository
import com.matnnegar.app.data.DocumentRevisionEntity
import com.matnnegar.app.data.LegacyDataMigrator
import com.matnnegar.app.data.MatnDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private data class EditSnapshot(val title: String, val body: String)

private suspend fun readUtf8Uri(context: Context, uri: Uri, maxBytes: Int): String =
    withContext(Dispatchers.IO) {
        val output = ByteArrayOutputStream()
        context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= maxBytes) { "فایل از اندازه مجاز بزرگ‌تر است." }
                output.write(buffer, 0, count)
            }
        } ?: error("Unable to open selected file")
        String(output.toByteArray(), Charsets.UTF_8)
    }

private suspend fun writeUtf8Uri(context: Context, uri: Uri, text: String) =
    withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
            it.write(text)
            it.flush()
        } ?: error("Unable to open destination for writing")
    }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MatnNegarApp(intent?.data) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }
}

@Composable
private fun MatnNegarApp(importUri: Uri? = null) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val repository = remember { DocumentRepository(MatnDatabase.get(context).documents()) }
    val legacyMigrator = remember { LegacyDataMigrator(context, repository) }
    val backupManager = remember { BackupManager(repository) }
    val scope = rememberCoroutineScope()
    var document by remember { mutableStateOf<DocumentEntity?>(null) }
    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var fileDirty by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(TextFieldValue("")) }
    var title by remember { mutableStateOf("متن‌نگار") }
    var selectedPage by remember { mutableStateOf(0) }
    var insertMenuExpanded by remember { mutableStateOf(false) }
    val undo = remember { mutableStateListOf<EditSnapshot>() }
    val redo = remember { mutableStateListOf<EditSnapshot>() }
    var saved by remember { mutableStateOf(true) }
    var startupWarning by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<DocumentRevisionEntity>>(emptyList()) }
    var showHistory by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showDocuments by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showFindReplace by remember { mutableStateOf(false) }
    var showUserMessages by remember { mutableStateOf(false) }
    var focusMode by remember { mutableStateOf(false) }
    var previewFilter by remember { mutableStateOf("") }
    var showGoToLine by remember { mutableStateOf(false) }
    var lineNumberInput by remember { mutableStateOf("") }
    var showDiff by remember { mutableStateOf(false) }
    var diffLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var documentList by remember { mutableStateOf<List<DocumentEntity>>(emptyList()) }
    var pendingDeleteDocument by remember { mutableStateOf<DocumentEntity?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var userMessageResults by remember { mutableStateOf<List<Pair<DocumentEntity, ParsedMessage>>>(emptyList()) }
    var searchUseRegex by remember { mutableStateOf(false) }
    var pendingBackupJson by remember { mutableStateOf<String?>(null) }
    var collapsedBoxIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var fontSize by remember { mutableStateOf(14f) }
    var fontFamilyName by remember { mutableStateOf("B Lotus") }
    var fontMenuExpanded by remember { mutableStateOf(false) }
    var lineSpacing by remember { mutableStateOf(1.4f) }
    var darkTheme by remember { mutableStateOf(true) }
    var blueNight by remember { mutableStateOf(false) }
    var systemTheme by remember { mutableStateOf(false) }
    var autoNight by remember { mutableStateOf(false) }
    var showLineNumbers by remember { mutableStateOf(false) }
    var editVersion by remember { mutableStateOf(0L) }
    val saveMutex = remember { Mutex() }
    val parsedDocument = remember(draft.text) { TextParser.parse(draft.text) }
    val editorCodeRanges = remember(parsedDocument) {
        parsedDocument.allBoxes.filter { it.isCode }.map { it.startOffset to it.endOffset }
    }
    val lineCount = if (draft.text.isEmpty()) 0 else draft.text.count { it == '\n' } + 1
    val maxBoxDepth = parsedDocument.allBoxes.maxOfOrNull { it.depth + 1 } ?: 0
    val editorTransformation = remember(editorCodeRanges, showLineNumbers) {
        SyntaxLtrTransformation(editorCodeRanges, showLineNumbers)
    }
    val editorFontFamily = remember(fontFamilyName) {
        fun installedOrFallback(name: String, fallback: FontFamily): FontFamily {
            val requested = Typeface.create(name, Typeface.NORMAL)
            return if (requested == Typeface.DEFAULT) fallback else FontFamily(requested)
        }
        when (fontFamilyName) {
            "Vazirmatn" -> FontFamily(Font(R.font.vazirmatn_regular))
            "B Lotus" -> installedOrFallback("B Lotus", FontFamily.Serif)
            "Sahel" -> installedOrFallback("Sahel", FontFamily.SansSerif)
            "Noto Naskh Arabic" -> installedOrFallback("Noto Naskh Arabic", FontFamily.Serif)
            "Monospace" -> FontFamily.Monospace
            "Sans Serif" -> FontFamily.SansSerif
            else -> FontFamily.Serif
        }
    }
    var editorTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val editorOffsetMapping = remember(draft.text, editorTransformation) {
        editorTransformation.filter(AnnotatedString(draft.text)).offsetMapping
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val current = document ?: error("No active document")
                    writeUtf8Uri(context, uri, draft.text)
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }
                    repository.save(current.copy(title = title, body = draft.text))
                    sourceUri = uri
                    repository.saveSetting("document.source_uri.${current.id}", uri.toString())
                    repository.saveSetting("document.file_dirty.${current.id}", "false")
                    document = current.copy(title = title, body = draft.text, updatedAt = System.currentTimeMillis())
                    fileDirty = false
                    saved = true
                    undo.clear()
                    redo.clear()
                    startupWarning = null
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    fileDirty = true
                    startupWarning = "ذخیره در مقصد انتخاب‌شده ناموفق بود؛ نسخه کاری داخلی محفوظ مانده است."
                }
            }
        }
    }
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingBackupJson
        if (uri != null && json != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(json)
                } ?: error("Unable to open backup destination")
            }.onFailure {
                startupWarning = "ساخت فایل پشتیبان انجام نشد."
            }
        }
        pendingBackupJson = null
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = readUtf8Uri(context, uri, 25 * 1024 * 1024)
                    val result = backupManager.restoreMerge(json)
                    documentList = repository.allDocuments()
                    val restoredSettings = repository.settings().associate { it.key to it.value }
                    document?.id?.let { currentId ->
                        val collapsedRaw = restoredSettings["settings.collapsed_$currentId"] ?: "[]"
                        collapsedBoxIds = runCatching {
                            val values = JSONArray(collapsedRaw)
                            (0 until values.length()).map { values.getString(it) }.toSet()
                        }.getOrDefault(emptySet())
                    }
                    fontSize = restoredSettings["settings.font_size"]?.toFloatOrNull()?.coerceIn(12f, 20f) ?: fontSize
                    fontFamilyName = restoredSettings["settings.font_family"] ?: fontFamilyName
                    lineSpacing = restoredSettings["settings.line_height"]?.toFloatOrNull()?.coerceIn(1.2f, 2.0f) ?: lineSpacing
                    val restoredTheme = restoredSettings["theme.theme"]
                    if (restoredTheme != null) {
                        blueNight = restoredTheme.equals("blue-night", ignoreCase = true) || restoredTheme.equals("blue_night", ignoreCase = true)
                        systemTheme = restoredTheme.equals("system", ignoreCase = true)
                        autoNight = restoredTheme.equals("auto", ignoreCase = true) ||
                            restoredSettings["settings.auto_night"]?.toBooleanStrictOrNull() == true
                        showLineNumbers = restoredSettings["settings.show_line_numbers"]?.toBooleanStrictOrNull() ?: showLineNumbers
                        darkTheme = when {
                            autoNight -> {
                                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                                hour >= 22 || hour < 6
                            }
                            blueNight -> true
                            systemTheme -> darkTheme
                            else -> !restoredTheme.equals("light", ignoreCase = true)
                        }
                    }
                    startupWarning = "بازیابی ادغامی انجام شد: ${result.documents} سند، ${result.revisions} نسخه و ${result.settings} تنظیم."
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    startupWarning = "فایل پشتیبان معتبر نیست یا بازیابی آن انجام نشد؛ داده‌های فعلی حذف نشده‌اند."
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            legacyMigrator.migrateDocumentsIfNeeded()
            legacyMigrator.migrateSettingsIfNeeded()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            startupWarning = "بخشی از اطلاعات قدیمی منتقل نشد؛ نسخه قدیمی اطلاعات محفوظ است و مهاجرت در اجرای بعدی دوباره تلاش می‌شود."
        }
        try {
            val loaded = repository.loadOrCreate()
            val storedSettings = repository.settings().associate { it.key to it.value }
            fontSize = storedSettings["settings.font_size"]?.toFloatOrNull()?.coerceIn(12f, 20f) ?: 14f
            fontFamilyName = storedSettings["settings.font_family"] ?: "B Lotus"
            lineSpacing = storedSettings["settings.line_height"]?.toFloatOrNull()?.coerceIn(1.2f, 2.0f) ?: 1.4f
            val savedTheme = storedSettings["theme.theme"] ?: "dark"
            blueNight = savedTheme.equals("blue-night", ignoreCase = true) || savedTheme.equals("blue_night", ignoreCase = true)
            systemTheme = savedTheme.equals("system", ignoreCase = true)
            autoNight = savedTheme.equals("auto", ignoreCase = true) ||
                storedSettings["settings.auto_night"]?.toBooleanStrictOrNull() == true
            showLineNumbers = storedSettings["settings.show_line_numbers"]?.toBooleanStrictOrNull() ?: false
            darkTheme = when {
                systemTheme -> true
                autoNight -> java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) >= 22 ||
                    java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) < 6
                blueNight -> true
                else -> !savedTheme.equals("light", ignoreCase = true)
            }
            document = loaded
            title = loaded.title
            val source = storedSettings["document.source_uri.${loaded.id}"]
            sourceUri = source?.takeIf { it.isNotBlank() }?.let(Uri::parse)
            fileDirty = storedSettings["document.file_dirty.${loaded.id}"]?.toBooleanStrictOrNull()
                ?: (sourceUri != null)
            draft = TextFieldValue(loaded.body, TextRange(loaded.body.length))
            if (importUri != null) {
                val importedText = readUtf8Uri(context, importUri, 10 * 1024 * 1024)
                if (importedText != null) {
                    val importedTitle = importUri.lastPathSegment
                        ?.substringAfterLast(':')
                        ?.substringAfterLast('/')
                        ?.substringBeforeLast('.')
                        ?.takeIf { it.isNotBlank() }
                        ?: "سند واردشده"
                    val importedDocument = repository.createDocument(importedTitle)
                    repository.save(importedDocument.copy(body = importedText))
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            importUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }
                    repository.saveSetting("document.source_uri.${importedDocument.id}", importUri.toString())
                    repository.saveSetting("document.file_dirty.${importedDocument.id}", "false")
                    document = importedDocument.copy(body = importedText, updatedAt = System.currentTimeMillis())
                    sourceUri = importUri
                    fileDirty = false
                    title = importedTitle
                    draft = TextFieldValue(importedText, TextRange(importedText.length))
                    saved = true
                } else {
                    startupWarning = "خواندن فایل ورودی ممکن نشد."
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            startupWarning = "پایگاه داده در دسترس نیست؛ برای جلوگیری از ازدست‌رفتن نوشته‌ها، ویرایش تا بازیابی ذخیره‌سازی غیرفعال است. اطلاعات قدیمی حذف نشده‌اند."
        }
    }

    fun recordEdit(value: TextFieldValue) {
        if (value.text != draft.text) {
            undo.add(EditSnapshot(title, draft.text))
            if (undo.size > 100) undo.removeAt(0)
            redo.clear()
            editVersion++
            saved = false
            fileDirty = true
            document?.id?.let { id -> scope.launch { repository.saveSetting("document.file_dirty.$id", "true") } }
        }
        draft = value
        if (value.text != document?.body) scope.launch { persistSnapshot() }
    }

    fun recordTitle(value: String) {
        if (value != title) {
            undo.add(EditSnapshot(title, draft.text))
            if (undo.size > 100) undo.removeAt(0)
            redo.clear()
            title = value
            editVersion++
            saved = false
            fileDirty = true
            document?.id?.let { id -> scope.launch { repository.saveSetting("document.file_dirty.$id", "true") } }
            scope.launch { persistSnapshot() }
        }
    }

    fun insertTemplate(template: String, cursorInTemplate: Int = template.length) {
        val start = draft.selection.min.coerceIn(0, draft.text.length)
        val end = draft.selection.max.coerceIn(start, draft.text.length)
        val updatedText = draft.text.substring(0, start) + template + draft.text.substring(end)
        val cursor = (start + cursorInTemplate).coerceIn(0, updatedText.length)
        recordEdit(TextFieldValue(updatedText, TextRange(cursor)))
        insertMenuExpanded = false
    }

    suspend fun persistSnapshot() {
        saveMutex.withLock {
            val current = document ?: return@withLock
            val versionAtSave = editVersion
            val snapshot = current.copy(title = title, body = draft.text)
            try {
                repository.persistWorkingCopy(snapshot)
                document = snapshot.copy(updatedAt = System.currentTimeMillis())
                val saveIsCurrent = editVersion == versionAtSave
                saved = saveIsCurrent
                if (saveIsCurrent && fileDirty) {
                    repository.saveSetting("document.file_dirty.${current.id}", "true")
                }
                if (!saveIsCurrent) {
                    scope.launch {
                        delay(500)
                        persistSnapshot()
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                saved = false
                startupWarning = "ذخیره‌سازی ناموفق بود؛ اتصال پایگاه داده یا فضای دستگاه را بررسی کنید."
            }
        }
    }

    fun toggleBoxCollapse(boxId: String) {
        val documentId = document?.id ?: return
        val next = if (boxId in collapsedBoxIds) collapsedBoxIds - boxId else collapsedBoxIds + boxId
        collapsedBoxIds = next
        val json = JSONArray().apply { next.forEach { put(it) } }.toString()
        scope.launch { repository.saveSetting("settings.collapsed_$documentId", json) }
    }

    LaunchedEffect(document?.id) {
        previewFilter = ""
        val documentId = document?.id ?: return@LaunchedEffect
        val settings = repository.settings().associate { it.key to it.value }
        sourceUri = settings["document.source_uri.$documentId"]
            ?.takeIf { it.isNotBlank() }?.let(Uri::parse)
        fileDirty = settings["document.file_dirty.$documentId"]?.toBooleanStrictOrNull()
            ?: (sourceUri == null)
        val raw = settings["settings.collapsed_$documentId"] ?: "[]"
        collapsedBoxIds = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.getString(it) }.toSet()
        }.getOrDefault(emptySet())
    }

    BackHandler {
        if (selectedPage == 1) {
            selectedPage = 0
        } else {
            scope.launch {
                persistSnapshot()
                if (saved) (context as? Activity)?.finish()
                else startupWarning = "ذخیره انجام نشد؛ برنامه بسته نشد تا نوشته‌های شما محفوظ بماند."
            }
        }
    }

    val selectionModifier = rememberMultiStageTextSelectionModifier(
        body = draft,
        onBody = ::recordEdit,
        textLayout = editorTextLayout,
        offsetMapping = editorOffsetMapping
    )

    val hasUnsavedChanges = document?.let { it.title != title || it.body != draft.text } ?: false
    LaunchedEffect(draft.text, title, document?.id) {
        if (document == null || !hasUnsavedChanges) return@LaunchedEffect
        saved = false
        scope.launch { persistSnapshot() }
    }

    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = when {
            systemTheme -> if (systemDark) darkColorScheme() else lightColorScheme()
            autoNight -> if (darkTheme) darkColorScheme() else lightColorScheme()
            blueNight -> darkColorScheme(
                primary = Color(0xFF90CAF9),
                secondary = Color(0xFF80CBC4),
                background = Color(0xFF081525),
                surface = Color(0xFF10243A),
                surfaceVariant = Color(0xFF18324D)
            )
            darkTheme -> darkColorScheme()
            else -> lightColorScheme()
        }
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (focusMode) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { focusMode = false }) { Text("خروج از حالت تمرکز") }
                        }
                    }
                    startupWarning?.let { warning ->
                        Text(warning, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!focusMode) {
                        TextField(value = title, onValueChange = ::recordTitle, modifier = Modifier.fillMaxWidth(), enabled = document != null, singleLine = true, label = { Text("عنوان سند" + if (fileDirty) " *" else "") })
                        TabRow(selectedTabIndex = selectedPage) {
                            Tab(
                                selectedPage == 0,
                                onClick = { selectedPage = 0 },
                                icon = { Icon(Icons.Filled.Edit, contentDescription = "ویرایشگر") }
                            )
                            Tab(
                                selectedPage == 1,
                                onClick = { selectedPage = 1 },
                                icon = { Icon(Icons.Filled.Visibility, contentDescription = "پیش‌نمایش") }
                            )
                        }
                    }
                    if (selectedPage == 0) {
                        if (!focusMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    if (undo.isNotEmpty()) {
                                        redo.add(EditSnapshot(title, draft.text))
                                        val restored = undo.removeAt(undo.lastIndex)
                                        title = restored.title
                                        draft = TextFieldValue(restored.body, TextRange(restored.body.length))
                                        editVersion++
                                        saved = false
                                        fileDirty = true
                                    }
                                },
                                enabled = undo.isNotEmpty() && document != null
                            ) { Icon(Icons.Filled.Undo, contentDescription = "برگشت") }
                            IconButton(
                                onClick = {
                                    if (redo.isNotEmpty()) {
                                        undo.add(EditSnapshot(title, draft.text))
                                        val restored = redo.removeAt(redo.lastIndex)
                                        title = restored.title
                                        draft = TextFieldValue(restored.body, TextRange(restored.body.length))
                                        editVersion++
                                        saved = false
                                        fileDirty = true
                                    }
                                },
                                enabled = redo.isNotEmpty() && document != null
                            ) { Icon(Icons.Filled.Redo, contentDescription = "بازانجام") }
                            IconButton(
                                onClick = {
                                    val current = document ?: return@IconButton
                                    val target = sourceUri
                                    if (target == null) {
                                        val safeName = title.trim().ifBlank { "MatnNegar" }
                                            .replace(Regex("[\\\\/:*?\\\"<>|]"), "_")
                                        exportLauncher.launch("$safeName.txt")
                                    } else {
                                        scope.launch {
                                            try {
                                                writeUtf8Uri(context, target, draft.text)
                                                repository.save(current.copy(title = title, body = draft.text))
                                                repository.saveSetting("document.file_dirty.${current.id}", "false")
                                                document = current.copy(title = title, body = draft.text, updatedAt = System.currentTimeMillis())
                                                fileDirty = false
                                                saved = true
                                                undo.clear()
                                                redo.clear()
                                                startupWarning = null
                                            } catch (error: CancellationException) {
                                                throw error
                                            } catch (_: Exception) {
                                                fileDirty = true
                                                startupWarning = "ذخیره در فایل اصلی ناموفق بود؛ تغییرات در فضای کاری متن‌نگار محفوظ است."
                                            }
                                        }
                                    }
                                },
                                enabled = document != null
                            ) { Icon(Icons.Filled.Save, contentDescription = "ذخیره") }
                            IconButton(onClick = { showSettings = true }) {
                                Icon(Icons.Filled.Settings, contentDescription = "تنظیمات")
                            }
                            IconButton(
                                onClick = {
                                    val current = document ?: return@IconButton
                                    scope.launch {
                                        history = repository.revisions(current.id)
                                        showHistory = true
                                    }
                                },
                                enabled = document != null
                            ) { Icon(Icons.Filled.History, contentDescription = "تاریخچه") }
                            Box {
                                OutlinedButton(onClick = { insertMenuExpanded = true }, enabled = document != null) { Text("+") }
                                DropdownMenu(
                                    expanded = insertMenuExpanded,
                                    onDismissRequest = { insertMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("جعبه خالی") },
                                        onClick = {
                                            val snippet = "\"\"\"[عنوان]\n\n\"\"\""
                                            insertTemplate(snippet, snippet.indexOf("\n") + 1)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("جعبه کد (Python)") },
                                        onClick = {
                                            val snippet = "\"\"\"[python]\n\n\"\"\""
                                            insertTemplate(snippet, snippet.indexOf("\n") + 1)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("پیام کاربر") },
                                        onClick = {
                                            val snippet = "[کاربر]\n\n[/کاربر]"
                                            insertTemplate(snippet, snippet.indexOf("\n") + 1)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("پیام برنامه") },
                                        onClick = {
                                            val snippet = "[برنامه]\n\n[/برنامه]"
                                            insertTemplate(snippet, snippet.indexOf("\n") + 1)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("پیوند") },
                                        onClick = { insertTemplate("پیوند[متن نمایشی](https://example.com)") }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("یال درختی") },
                                        onClick = { insertTemplate("والد --> فرزند") }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("جدول دو ستونی") },
                                        onClick = {
                                            val snippet = "| ستون ۱ | ستون ۲ |\n---\n| سلول ۱ | سلول ۲ |"
                                            insertTemplate(snippet)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("پشتیبان‌گیری همه اسناد (JSON)") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            scope.launch {
                                                pendingBackupJson = backupManager.exportJson()
                                                backupLauncher.launch("MatnNegar-backup.json")
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("بازیابی پشتیبان (ادغام)") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            restoreLauncher.launch(arrayOf("application/json", "text/json", "*/*"))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("ذخیره به‌عنوان فایل متنی") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            val safeName = title.trim().ifBlank { "MatnNegar" }
                                                .replace(Regex("[\\\\/:*?\\\"<>|]"), "_")
                                            exportLauncher.launch("$safeName.txt")
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("اشتراک‌گذاری متن خام") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            val send = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, title)
                                                putExtra(Intent.EXTRA_TEXT, draft.text)
                                            }
                                            context.startActivity(Intent.createChooser(send, "اشتراک‌گذاری متن"))
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("فهرست اسناد") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            scope.launch {
                                                documentList = repository.allDocuments()
                                                showDocuments = true
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("سند جدید") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            scope.launch {
                                                persistSnapshot()
                                                if (!saved) {
                                                    startupWarning = "سند فعلی ذخیره نشد؛ برای جلوگیری از ازدست‌رفتن تغییرات، جابه‌جایی لغو شد."
                                                    return@launch
                                                }
                                                val created = repository.createDocument()
                                                document = created
                                                sourceUri = null
                                                fileDirty = true
                                                title = created.title
                                                draft = TextFieldValue("", TextRange(0))
                                                undo.clear()
                                                redo.clear()
                                                saved = true
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("یافتن و جایگزینی در سند") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            showFindReplace = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("پیام‌های کاربر") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            scope.launch {
                                                persistSnapshot()
                                                if (!saved) {
                                                    startupWarning = "سند فعلی ذخیره نشد؛ نمایه پیام‌ها به‌روز نشد."
                                                    return@launch
                                                }
                                                userMessageResults = repository.allDocuments().flatMap { item ->
                                                    TextParser.parse(item.body).messages
                                                        .filter { it.role == "user" }
                                                        .map { item to it }
                                                }
                                                showUserMessages = true
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("یادداشت سریع") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            scope.launch {
                                                persistSnapshot()
                                                if (!saved) {
                                                    startupWarning = "سند فعلی ذخیره نشد؛ ایجاد یادداشت سریع لغو شد."
                                                    return@launch
                                                }
                                                val now = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.ROOT).format(java.util.Date())
                                                val created = repository.createDocument("یادداشت $now")
                                                document = created
                                                sourceUri = null
                                                fileDirty = true
                                                title = created.title
                                                draft = TextFieldValue("", TextRange(0))
                                                undo.clear()
                                                redo.clear()
                                                saved = true
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (focusMode) "خروج از حالت تمرکز" else "حالت تمرکز") },
                                        onClick = {
                                            focusMode = !focusMode
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("پرش به خط") },
                                        onClick = {
                                            lineNumberInput = ""
                                            showGoToLine = true
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("مقایسه با نسخه قبل") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            scope.launch {
                                                val current = document ?: return@launch
                                                val previous = repository.revisions(current.id)
                                                    .firstOrNull { it.body != draft.text || it.title != title }
                                                diffLines = if (previous == null) {
                                                    listOf("نسخه قبلی موجود نیست.")
                                                } else {
                                                    DiffEngine.diff(previous.body, draft.text)
                                                }
                                                showDiff = true
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("جست‌وجوی اسناد") },
                                        onClick = {
                                            insertMenuExpanded = false
                                            searchQuery = ""
                                            searchResults = emptyList()
                                            searchUseRegex = false
                                            showSearch = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("کپی کل متن") },
                                        onClick = {
                                            clipboard.setText(AnnotatedString(draft.text))
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("انتخاب همه متن") },
                                        onClick = {
                                            draft = draft.copy(selection = TextRange(0, draft.text.length))
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("انتخاب کلمه") },
                                        onClick = {
                                            draft = draft.copy(selection = SelectionEngine.selectWord(draft.text, draft.selection.end))
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("انتخاب خط جاری") },
                                        onClick = {
                                            draft = draft.copy(selection = SelectionEngine.selectLine(draft.text, draft.selection.end))
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("گسترش انتخاب") },
                                        onClick = {
                                            draft = draft.copy(selection = SelectionEngine.expand(draft.text, draft.selection))
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("کوچک‌کردن انتخاب") },
                                        onClick = {
                                            draft = draft.copy(selection = SelectionEngine.contract(draft.text, draft.selection))
                                            insertMenuExpanded = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("خط جداکننده") },
                                        onClick = { insertTemplate("---") }
                                    )
                                }
                            }
                        }
                        } else {
                            TextButton(onClick = { focusMode = false }) { Text("خروج از حالت تمرکز") }
                        }
                        Surface(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                Modifier.fillMaxSize().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("متن سند", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                BasicTextField(
                                    value = draft,
                                    onValueChange = ::recordEdit,
                                    enabled = document != null,
                                    modifier = Modifier.weight(1f).fillMaxWidth().then(selectionModifier),
                                    onTextLayout = { editorTextLayout = it },
                                    textStyle = TextStyle(
                                        fontFamily = editorFontFamily,
                                        fontSize = fontSize.sp,
                                        lineHeight = (fontSize * lineSpacing).sp,
                                        textAlign = TextAlign.Start,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    visualTransformation = editorTransformation,
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    } else {
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextField(
                                value = previewFilter,
                                onValueChange = { previewFilter = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("جست‌وجو و فیلتر بلوک‌های پیش‌نمایش") }
                            )
                            StructuredPreview(
                                source = draft.text,
                                collapsedIds = collapsedBoxIds,
                                onToggleCollapse = ::toggleBoxCollapse,
                                onJumpToSource = { start, end ->
                                    draft = draft.copy(selection = TextRange(start, end))
                                    selectedPage = 0
                                },
                                filterText = previewFilter,
                                fontFamily = editorFontFamily
                            )
                        }
                    }
                    if (!focusMode) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("خط: $lineCount", style = MaterialTheme.typography.labelSmall)
                            Text("کاراکتر: ${draft.text.length}", style = MaterialTheme.typography.labelSmall)
                            Text("جعبه: ${parsedDocument.allBoxes.size}", style = MaterialTheme.typography.labelSmall)
                            Text("عمق: $maxBoxDepth", style = MaterialTheme.typography.labelSmall)
                            Text("جدول: ${parsedDocument.tables.size}", style = MaterialTheme.typography.labelSmall)
                            Text("پیوند: ${parsedDocument.links.size}", style = MaterialTheme.typography.labelSmall)
                            Text("پیام: ${parsedDocument.messages.size}", style = MaterialTheme.typography.labelSmall)
                            if (parsedDocument.errors.isNotEmpty()) {
                                Text("خطا: ${parsedDocument.errors.size}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(autoNight) {
        while (autoNight) {
            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            darkTheme = hour >= 22 || hour < 6
            delay(60_000)
        }
    }

    LaunchedEffect(searchQuery, showSearch, searchUseRegex) {
        if (!showSearch || searchQuery.isBlank()) {
            searchResults = emptyList()
        } else {
            delay(250)
            val documents = repository.allDocuments().toMutableList()
            val current = document
            if (current != null) {
                val updatedCurrent = current.copy(title = title, body = draft.text)
                val index = documents.indexOfFirst { it.id == current.id }
                if (index >= 0) documents[index] = updatedCurrent else documents.add(updatedCurrent)
            }
            searchResults = DocumentSearchEngine.search(documents, searchQuery, searchUseRegex)
        }
    }

    if (showDocuments) {
        AlertDialog(
            onDismissRequest = { showDocuments = false },
            title = { Text("اسناد ذخیره‌شده") },
            text = {
                if (documentList.isEmpty()) {
                    Text("هنوز سندی ذخیره نشده است.")
                } else {
                    LazyColumn {
                        items(documentList, key = { it.id }) { item ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title.ifBlank { "بدون عنوان" }, fontWeight = FontWeight.Bold)
                                    Text(
                                        item.body.take(72).replace("\n", " "),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                TextButton(onClick = { pendingDeleteDocument = item }) { Text("حذف") }
                                TextButton(onClick = {
                                    scope.launch {
                                        persistSnapshot()
                                        if (!saved) {
                                            startupWarning = "سند فعلی ذخیره نشد؛ جابه‌جایی انجام نشد."
                                            return@launch
                                        }
                                        val selected = repository.find(item.id) ?: return@launch
                                        document = selected
                                        sourceUri = repository.settings().firstOrNull { it.key == "document.source_uri.${selected.id}" }?.value
                                            ?.takeIf { it.isNotBlank() }?.let(Uri::parse)
                                        fileDirty = repository.settings().firstOrNull { it.key == "document.file_dirty.${selected.id}" }?.value
                                            ?.toBooleanStrictOrNull() ?: (sourceUri != null)
                                        title = selected.title
                                        draft = TextFieldValue(selected.body, TextRange(selected.body.length))
                                        undo.clear()
                                        redo.clear()
                                        saved = true
                                        showDocuments = false
                                    }
                                }) { Text("بازکردن") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDocuments = false }) { Text("بستن") }
            },
            dismissButton = {
                TextButton(onClick = {
                    scope.launch {
                        persistSnapshot()
                        if (!saved) {
                            startupWarning = "سند فعلی ذخیره نشد؛ ساخت سند جدید لغو شد."
                            return@launch
                        }
                        val created = repository.createDocument()
                        document = created
                        title = created.title
                        draft = TextFieldValue("", TextRange(0))
                        undo.clear()
                        redo.clear()
                        saved = true
                        showDocuments = false
                    }
                }) { Text("سند جدید") }
            }
        )
    }

    if (showUserMessages) {
        AlertDialog(
            onDismissRequest = { showUserMessages = false },
            title = { Text("پیام‌های کاربر") },
            text = {
                if (userMessageResults.isEmpty()) {
                    Text("در اسناد موجود پیامی با برچسب کاربر پیدا نشد.")
                } else {
                    LazyColumn {
                        items(
                            userMessageResults,
                            key = { "${it.first.id}_${it.second.startOffset}" }
                        ) { (sourceDocument, message) ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(sourceDocument.title, fontWeight = FontWeight.Bold)
                                Text(message.content.take(160), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = {
                                    scope.launch {
                                        persistSnapshot()
                                        if (!saved) {
                                            startupWarning = "سند فعلی ذخیره نشد؛ جابه‌جایی انجام نشد."
                                            return@launch
                                        }
                                        val selected = repository.find(sourceDocument.id) ?: return@launch
                                        document = selected
                                        title = selected.title
                                        draft = TextFieldValue(
                                            selected.body,
                                            TextRange(message.startOffset, message.endOffset)
                                        )
                                        selectedPage = 0
                                        undo.clear()
                                        redo.clear()
                                        saved = true
                                        showUserMessages = false
                                    }
                                }) { Text("رفتن به پیام") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showUserMessages = false }) { Text("بستن") } }
        )
    }

    pendingDeleteDocument?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDocument = null },
            title = { Text("حذف سند") },
            text = { Text("سند «${target.title}» و تاریخچه آن حذف شود؟") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val deletingCurrent = target.id == document?.id
                        repository.deleteDocument(target.id)
                        if (deletingCurrent) {
                            val replacement = repository.createDocument()
                            document = replacement
                            sourceUri = null
                            fileDirty = true
                            title = replacement.title
                            draft = TextFieldValue("", TextRange(0))
                            undo.clear()
                            redo.clear()
                            saved = true
                        }
                        documentList = repository.allDocuments()
                        pendingDeleteDocument = null
                    }
                }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDocument = null }) { Text("انصراف") }
            }
        )
    }

    if (showGoToLine) {
        AlertDialog(
            onDismissRequest = { showGoToLine = false },
            title = { Text("پرش به خط") },
            text = {
                TextField(
                    value = lineNumberInput,
                    onValueChange = { lineNumberInput = it.filter(Char::isDigit) },
                    singleLine = true,
                    label = { Text("شماره خط") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val requested = lineNumberInput.toIntOrNull()
                    val lineCount = if (draft.text.isEmpty()) 1 else draft.text.count { it == '\n' } + 1
                    if (requested == null || requested !in 1..lineCount) {
                        startupWarning = "شماره خط معتبر نیست."
                    } else {
                        var offset = 0
                        var currentLine = 1
                        while (currentLine < requested && offset < draft.text.length) {
                            if (draft.text[offset] == '\n') currentLine++
                            offset++
                        }
                        draft = draft.copy(selection = TextRange(offset))
                        selectedPage = 0
                    }
                    showGoToLine = false
                }) { Text("برو") }
            },
            dismissButton = { TextButton(onClick = { showGoToLine = false }) { Text("لغو") } }
        )
    }

    if (showDiff) {
        AlertDialog(
            onDismissRequest = { showDiff = false },
            title = { Text("مقایسه با نسخه قبل") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(diffLines) { line ->
                        val color = when {
                            line.startsWith("+") -> Color(0xFF2E7D32)
                            line.startsWith("-") -> Color(0xFFC62828)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Text(line, color = color, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDiff = false }) { Text("بستن") } }
        )
    }

    if (showFindReplace) {
        FindReplaceDialog(
            source = draft.text,
            onDismiss = { showFindReplace = false },
            onSelect = { start, end ->
                draft = draft.copy(selection = TextRange(start, end))
            },
            onReplace = { updated ->
                recordEdit(TextFieldValue(updated, TextRange(updated.length)))
                showFindReplace = false
            }
        )
    }

    if (showSearch) {
        AlertDialog(
            onDismissRequest = { showSearch = false },
            title = { Text("جست‌وجوی همه اسناد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("عبارت جست‌وجو") }
                    )
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = searchUseRegex, onCheckedChange = { searchUseRegex = it })
                        Text("جست‌وجوی Regex", style = MaterialTheme.typography.bodySmall)
                        Text("${searchResults.size} نتیجه", style = MaterialTheme.typography.labelSmall)
                    }
                    LazyColumn {
                        items(searchResults, key = { it.documentId }) { hit ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                Text(hit.documentTitle.ifBlank { "بدون عنوان" }, fontWeight = FontWeight.Bold)
                                Text(hit.snippet.ifBlank { "مطابقت در عنوان سند" }, style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = {
                                    scope.launch {
                                        persistSnapshot()
                                        if (!saved) {
                                            startupWarning = "سند فعلی ذخیره نشد؛ جابه‌جایی انجام نشد."
                                            return@launch
                                        }
                                        val selected = repository.find(hit.documentId) ?: return@launch
                                        document = selected
                                        title = selected.title
                                        val start = hit.offset.coerceIn(0, selected.body.length)
                                        val end = hit.matchEnd.coerceIn(start, selected.body.length)
                                        draft = TextFieldValue(selected.body, TextRange(start, end))
                                        selectedPage = 0
                                        undo.clear()
                                        redo.clear()
                                        saved = true
                                        showSearch = false
                                    }
                                }) { Text("بازکردن در محل نتیجه") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSearch = false }) { Text("بستن") }
            }
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("تنظیمات نمایش") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { systemTheme = false; autoNight = false; blueNight = false; darkTheme = true }) { Text("تاریک") }
                        OutlinedButton(onClick = { systemTheme = false; autoNight = false; blueNight = false; darkTheme = false }) { Text("روشن") }
                        OutlinedButton(onClick = { systemTheme = false; autoNight = false; blueNight = true; darkTheme = true }) { Text("آبی شبانه") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { systemTheme = true; autoNight = false; blueNight = false }) { Text("سیستم") }
                        OutlinedButton(onClick = {
                            autoNight = true
                            systemTheme = false
                            blueNight = false
                            val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                            darkTheme = hour >= 22 || hour < 6
                        }) { Text("شب خودکار") }
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = showLineNumbers, onCheckedChange = { showLineNumbers = it })
                        Text("نمایش شماره خطوط")
                    }
                    Text("فونت متن")
                    Text(
                        "وزیرمتن به‌صورت آفلاین همراه برنامه است؛ B Lotus، Sahel و Noto Naskh Arabic فقط در صورت نصب بودن روی دستگاه قابل استفاده‌اند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        OutlinedButton(onClick = { fontMenuExpanded = true }) { Text(fontFamilyName) }
                        DropdownMenu(expanded = fontMenuExpanded, onDismissRequest = { fontMenuExpanded = false }) {
                            listOf("B Lotus", "Vazirmatn", "Sahel", "Noto Naskh Arabic", "Sans Serif", "Monospace").forEach { font ->
                                DropdownMenuItem(
                                    text = { Text(font) },
                                    onClick = { fontFamilyName = font; fontMenuExpanded = false }
                                )
                            }
                        }
                    }
                    Text("اندازه قلم: ${fontSize.toInt()}")
                    Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 12f..20f)
                    Text("فاصله خطوط: ${"%.1f".format(lineSpacing)}")
                    Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1.2f..2.0f)
                    Text("تماس با ما", fontWeight = FontWeight.Bold)
                    Text("sayedabbasmoslimy7@gmail.com", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            clipboard.setText(AnnotatedString("sayedabbasmoslimy7@gmail.com"))
                        }) { Text("کپی ایمیل") }
                        TextButton(onClick = {
                            context.startActivity(
                                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:sayedabbasmoslimy7@gmail.com"))
                            )
                        }) { Text("ارسال ایمیل") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        repository.saveSetting("settings.font_size", fontSize.toString())
                        repository.saveSetting("settings.font_family", fontFamilyName)
                        repository.saveSetting("settings.line_height", lineSpacing.toString())
                        repository.saveSetting("theme.theme", when {
                            systemTheme -> "system"
                            autoNight -> "auto"
                            blueNight -> "blue_night"
                            darkTheme -> "dark"
                            else -> "light"
                        })
                        repository.saveSetting("settings.auto_night", autoNight.toString())
                        repository.saveSetting("settings.show_line_numbers", showLineNumbers.toString())
                    }
                    showSettings = false
                }) { Text("ذخیره تنظیمات") }
            },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text("انصراف") } }
        )
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text("تاریخچه سند") },
            text = {
                if (history.isEmpty()) {
                    Text("هنوز نسخه‌ای از سند ثبت نشده است.")
                } else {
                    LazyColumn {
                        items(history, key = { it.id }) { revision ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(revision.title.ifBlank { "بدون عنوان" }, fontWeight = FontWeight.Bold)
                                Text(
                                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(revision.timestamp)),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    revision.body.take(100).replace("\n", " "),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                TextButton(onClick = {
                                    title = revision.title
                                    draft = TextFieldValue(revision.body, TextRange(revision.body.length))
                                    editVersion++
                                    saved = false
                                    showHistory = false
                                }) { Text("بازیابی این نسخه") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistory = false }) { Text("بستن") }
            }
        )
    }
}
