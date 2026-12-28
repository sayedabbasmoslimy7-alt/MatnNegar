package com.matnnegar.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class UserMessageHit(
    val docId: String,
    val docTitle: String,
    val start: Int,
    val end: Int,
    val content: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserMessagesScreen(
    store: LocalStore,
    onBack: () -> Unit,
    onJump: (UserMessageHit) -> Unit
) {
    BackHandler { onBack() }

    val all = remember {
        store.documents().flatMap { doc ->
            TextParser.parse(doc.body).messages
                .filter { it.role == "user" }
                .map {
                    UserMessageHit(
                        docId = doc.id,
                        docTitle = doc.title,
                        start = it.startOffset,
                        end = it.endOffset,
                        content = it.content.trim()
                    )
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("پیام‌های کاربر") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "بازگشت") }
                }
            )
        }
    ) { padding ->
        if (all.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Forum, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    Text("پیام کاربری ثبت نشده", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("با الگوی [کاربر] ... [/کاربر] پیام بنویسید", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(all) { hit ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onJump(hit) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(12.dp).fillMaxWidth()) {
                            Text(hit.docTitle, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    hit.content.ifBlank { " " },
                                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}