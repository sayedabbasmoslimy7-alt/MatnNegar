package com.matnnegar.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

sealed class Screen {
    object DocumentList : Screen()
    object Search : Screen()
    object UserMessages : Screen()
    object Settings : Screen()
    object Contact : Screen()
    data class Editor(
        val docId: String,
        val focusStart: Int? = null,
        val focusEnd: Int? = null,
        val openPreview: Boolean = false,
        val focusInPreview: Boolean = false
    ) : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MatnNegarRoot(
                initialIntent = intent,
                onIntentConsumed = { intent = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

@Composable
fun MatnNegarRoot(
    initialIntent: Intent? = null,
    onIntentConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val store = remember { LocalStore(context) }
    var themeKey by remember { mutableStateOf(store.loadTheme()) }
    var screen by remember { mutableStateOf<Screen>(Screen.DocumentList) }
    var refresh by remember { mutableStateOf(0) }
    var highlight by remember { mutableStateOf<SelectionHighlight?>(null) }
    var pendingImport by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(initialIntent) {
        val intent = initialIntent ?: return@LaunchedEffect
        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return@LaunchedEffect
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            }.getOrDefault("")
            val name = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.substringAfterLast(':')
                ?: "فایل وارد شده"
            pendingImport = name.substringBeforeLast('.') to content
        }
        onIntentConsumed()
    }

    LaunchedEffect(pendingImport) {
        val imp = pendingImport ?: return@LaunchedEffect
        val doc = TfDocument(
            java.util.UUID.randomUUID().toString(),
            imp.first.ifBlank { "فایل وارد شده" },
            imp.second,
            System.currentTimeMillis()
        )
        store.saveDocument(doc)
        refresh++
        screen = Screen.Editor(doc.id)
        pendingImport = null
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MatnNegarTheme(themeKey) {
            when (val s = screen) {
                is Screen.DocumentList -> DocumentListScreen(
                    store = store,
                    refreshKey = refresh,
                    onOpen = { screen = Screen.Editor(it) },
                    onNew = {
                        val doc = store.newDocument()
                        refresh++
                        screen = Screen.Editor(doc.id)
                    },
                    onSearch = { screen = Screen.Search },
                    onUserMessages = { screen = Screen.UserMessages },
                    onSettings = { screen = Screen.Settings }
                )

                is Screen.Editor -> EditorScreen(
                    store = store,
                    docId = s.docId,
                    focusStart = s.focusStart,
                    focusEnd = s.focusEnd,
                    openPreviewInitially = s.openPreview,
                    focusInPreviewInitially = s.focusInPreview,
                    highlight = highlight,
                    onClearHighlight = { highlight = null },
                    onBack = { refresh++; screen = Screen.DocumentList }
                )

                is Screen.Search -> SearchScreen(
                    store = store,
                    onBack = { screen = Screen.DocumentList },
                    onOpen = { hit ->
                        highlight = SelectionHighlight(
                            docId = hit.documentId,
                            start = hit.offset,
                            end = hit.offset + hit.query.length
                        )
                        screen = Screen.Editor(
                            docId = hit.documentId,
                            focusStart = hit.offset,
                            focusEnd = hit.offset + hit.query.length,
                            openPreview = false
                        )
                    }
                )

                is Screen.UserMessages -> UserMessagesScreen(
                    store = store,
                    onBack = { screen = Screen.DocumentList },
                    onJump = { hit ->
                        highlight = SelectionHighlight(
                            docId = hit.docId,
                            start = hit.start,
                            end = hit.end
                        )
                        screen = Screen.Editor(
                            docId = hit.docId,
                            focusStart = hit.start,
                            focusEnd = hit.end,
                            openPreview = true,
                            focusInPreview = true
                        )
                    }
                )

                is Screen.Settings -> SettingsScreen(
                    store = store,
                    currentTheme = themeKey,
                    onThemeChange = { themeKey = it; store.saveTheme(it) },
                    onBack = { screen = Screen.DocumentList },
                    onContact = { screen = Screen.Contact }
                )

                is Screen.Contact -> ContactScreen(
                    onBack = { screen = Screen.Settings }
                )
            }
        }
    }
}