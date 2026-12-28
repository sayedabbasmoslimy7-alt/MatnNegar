package com.matnnegar.app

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
    object Settings : Screen()
    object Contact : Screen()
    data class Editor(val docId: String) : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MatnNegarRoot() }
    }
}

@Composable
fun MatnNegarRoot() {
    val context = LocalContext.current
    val store = remember { LocalStore(context) }
    var themeKey by remember { mutableStateOf(store.loadTheme()) }
    var screen by remember { mutableStateOf<Screen>(Screen.DocumentList) }
    var refresh by remember { mutableStateOf(0) }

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
                    onSettings = { screen = Screen.Settings }
                )
                is Screen.Editor -> EditorScreen(
                    store = store,
                    docId = s.docId,
                    onBack = { refresh++; screen = Screen.DocumentList }
                )
                is Screen.Search -> SearchScreen(
                    store = store,
                    onBack = { screen = Screen.DocumentList },
                    onOpen = { screen = Screen.Editor(it) }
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