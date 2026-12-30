package com.matnnegar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import com.matnnegar.app.data.DocumentEntity
import com.matnnegar.app.data.DocumentRepository
import com.matnnegar.app.data.MatnDatabase
import com.matnnegar.app.parser.DocumentBlock
import com.matnnegar.app.parser.DocumentParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MatnNegarApp() }
    }
}

@Composable
private fun MatnNegarApp() {
    val context = LocalContext.current
    val repository = remember { DocumentRepository(MatnDatabase.get(context).documents()) }
    val scope = rememberCoroutineScope()
    var document by remember { mutableStateOf<DocumentEntity?>(null) }
    var draft by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("متن‌نگار") }
    var selectedPage by remember { mutableStateOf(0) }
    val undo = remember { mutableStateListOf<String>() }
    val redo = remember { mutableStateListOf<String>() }
    var saved by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val loaded = repository.loadOrCreate()
        document = loaded
        title = loaded.title
        draft = loaded.body
    }

    suspend fun persistSnapshot() {
        val current = document ?: return
        val snapshot = current.copy(title = title, body = draft)
        try {
            repository.save(snapshot)
            document = snapshot.copy(updatedAt = System.currentTimeMillis())
            if (draft == snapshot.body && title == snapshot.title) {
                saved = true
                undo.clear()
                redo.clear()
            } else {
                saved = false
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            saved = false
        }
    }

    LaunchedEffect(draft, title, document?.id) {
        if (document == null) return@LaunchedEffect
        saved = false
        delay(1200)
        persistSnapshot()
    }

    MaterialTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("متن‌نگار", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(if (saved) "ذخیره شد" else "ذخیره‌نشده", color = if (saved) Color(0xFF388E3C) else Color(0xFFB26A00))
                    }
                    TextField(value = title, onValueChange = { title = it; saved = false }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("عنوان سند") })
                    TabRow(selectedTabIndex = selectedPage) {
                        Tab(selectedPage == 0, onClick = { selectedPage = 0 }, text = { Text("ویرایشگر") })
                        Tab(selectedPage == 1, onClick = { selectedPage = 1 }, text = { Text("پیش‌نمایش") })
                    }
                    if (selectedPage == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                if (undo.isNotEmpty()) { redo.add(draft); draft = undo.removeAt(undo.lastIndex) }
                            }, enabled = undo.isNotEmpty()) { Text("برگشت") }
                            OutlinedButton(onClick = {
                                if (redo.isNotEmpty()) { undo.add(draft); draft = redo.removeAt(redo.lastIndex) }
                            }, enabled = redo.isNotEmpty()) { Text("بازانجام") }
                            Button(onClick = { scope.launch { persistSnapshot() } }) { Text("ذخیره") }
                        }
                        TextField(
                            value = draft,
                            onValueChange = { value ->
                                if (value != draft) {
                                    undo.add(draft)
                                    if (undo.size > 100) undo.removeAt(0)
                                    redo.clear()
                                    draft = value\n                                    saved = false
                                }
                            },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, textAlign = TextAlign.Start),
                            label = { Text("متن سند") }
                        )
                    } else {
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            DocumentParser.parse(draft).forEach { block ->
                                when (block) {
                                    is DocumentBlock.Heading -> Text(block.text, fontSize = (24 - block.level * 2).sp, fontWeight = FontWeight.Bold)
                                    is DocumentBlock.TreeEdge -> Text("├─ " + block.parent + " ← " + block.child, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                                    is DocumentBlock.Divider -> androidx.compose.material3.HorizontalDivider()
                                    is DocumentBlock.Paragraph -> Text(block.text, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
