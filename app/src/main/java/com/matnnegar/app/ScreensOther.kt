package com.matnnegar.app

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.LocalTextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

data class SearchHitItem(
    val documentId: String,
    val documentTitle: String,
    val snippet: String,
    val offset: Int,
    val query: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    store: LocalStore,
    onBack: () -> Unit,
    onOpen: (SearchHitItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    val hits = remember(query, useRegex) { store.search(query, useRegex) }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جست‌وجو") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "بازگشت") }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(if (useRegex) "الگوی Regex…" else "عبارت مورد نظر… (OR برای یا)") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                singleLine = true
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = useRegex, onCheckedChange = { useRegex = it })
                Spacer(Modifier.width(6.dp))
                Text("جست‌وجوی Regex", fontSize = 13.sp)
            }
            if (query.isBlank()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("برای جست‌وجو تایپ کنید", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else if (hits.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("نتیجه‌ای یافت نشد", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(hits, key = { it.documentId }) { hit ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onOpen(
                                    SearchHitItem(
                                        documentId = hit.documentId,
                                        documentTitle = hit.documentTitle,
                                        snippet = hit.snippet,
                                        offset = hit.offset,
                                        query = query
                                    )
                                )
                            },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(hit.documentTitle, fontWeight = FontWeight.SemiBold)
                                Text(hit.snippet, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
fun SettingsScreen(
    store: LocalStore,
    currentTheme: String,
    onThemeChange: (String) -> Unit,
    onBack: () -> Unit,
    onContact: () -> Unit
) {
    var fontSize by remember { mutableStateOf(store.loadFontSize().coerceIn(10f, 40f)) }
    var lineHeight by remember { mutableStateOf(store.loadLineHeight()) }
    var fontFamilyKey by remember { mutableStateOf(store.loadFontFamily()) }
    var fontWeightKey by remember { mutableStateOf(store.loadFontWeight()) }
    var fontMenuExpanded by remember { mutableStateOf(false) }
    var autoNight by remember { mutableStateOf(store.loadAutoNight()) }
    var showLineNumbers by remember { mutableStateOf(store.loadShowLineNumbers()) }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تنظیمات") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "بازگشت") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState())
        ) {
            Text("پوسته", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            AppTheme.values().forEach { theme ->
                Row(
                    Modifier.fillMaxWidth().clickable { onThemeChange(theme.key) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = currentTheme == theme.key, onClick = { onThemeChange(theme.key) })
                    Spacer(Modifier.width(8.dp))
                    Text(theme.label)
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = autoNight,
                    onCheckedChange = {
                        autoNight = it
                        store.saveAutoNight(it)
                        onThemeChange(if (it) AppTheme.AUTO.key else AppTheme.DARK.key)
                    }
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("شب خودکار", fontWeight = FontWeight.SemiBold)
                    Text("ساعت ۲۲ تا ۶ → تیره، بقیه → روشن", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = showLineNumbers,
                    onCheckedChange = {
                        showLineNumbers = it
                        store.saveShowLineNumbers(it)
                    }
                )
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("شماره خطوط", fontWeight = FontWeight.SemiBold)
                    Text("نمایش شماره خطوط در ویرایشگر", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Text("خانواده فونت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Box {
                OutlinedButton(onClick = { fontMenuExpanded = true }) {
                    Text(AppTypography.label(fontFamilyKey))
                    Icon(Icons.Default.ArrowDropDown, null)
                }
                DropdownMenu(expanded = fontMenuExpanded, onDismissRequest = { fontMenuExpanded = false }) {
                    DropdownMenuItem(text = { Text("Vazirmatn — وزیرمتن") }, onClick = {
                        fontFamilyKey = "vazirmatn"; store.saveFontFamily(fontFamilyKey); fontMenuExpanded = false
                    })
                    DropdownMenuItem(text = { Text("Sahel — ساحل") }, onClick = {
                        fontFamilyKey = "sahel"; store.saveFontFamily(fontFamilyKey); fontMenuExpanded = false
                    })
                    DropdownMenuItem(text = { Text("Noto Naskh Arabic") }, onClick = {
                        fontFamilyKey = "noto_naskh"; store.saveFontFamily(fontFamilyKey); fontMenuExpanded = false
                    })
                    DropdownMenuItem(text = { Text("سیستم — Sans Serif") }, onClick = {
                        fontFamilyKey = "system"; store.saveFontFamily(fontFamilyKey); fontMenuExpanded = false
                    })
                    DropdownMenuItem(
                        enabled = false,
                        text = { Text("B Lotus — نیازمند فایل و مجوز درج در برنامه") },
                        onClick = {}
                    )
                }
            }
            Text("B Lotus پس از دریافت فایل مجازِ قابل‌درج در اپلیکیشن فعال می‌شود.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(Modifier.height(16.dp))
            Text("ضخامت فونت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("light" to "نازک", "normal" to "معمولی", "bold" to "ضخیم").forEach { (key, label) ->
                    FilterChip(
                        selected = fontWeightKey == key,
                        onClick = { fontWeightKey = key; store.saveFontWeight(key) },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Text("اندازه فونت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("${fontSize.toInt()} sp", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = fontSize,
                onValueChange = { fontSize = it; store.saveFontSize(it) },
                valueRange = 10f..40f,
                steps = 29
            )

            Spacer(Modifier.height(12.dp))
            Text("فاصله خطوط", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("%.1f".format(lineHeight), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Slider(
                value = lineHeight,
                onValueChange = { lineHeight = it; store.saveLineHeight(it) },
                valueRange = 1.2f..2.0f,
                steps = 7
            )

            Spacer(Modifier.height(14.dp))
            Text("پیش‌نمایش زنده", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    "متن‌نگار؛ نمونه فارسی و English 123",
                    modifier = Modifier.padding(14.dp),
                    style = LocalTextStyle.current.copy(
                        fontFamily = AppTypography.family(fontFamilyKey),
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize * lineHeight).sp,
                        fontWeight = AppTypography.weight(fontWeightKey)
                    )
                )
            }

            Spacer(Modifier.height(28.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onContact).padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Email, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("تماس با ما", fontWeight = FontWeight.SemiBold)
                    Text("ارسال پیام به سازنده", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Default.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactScreen(onBack: () -> Unit) {
    val email = "sayedabbasmoslimy7@gmail.com"
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تماس با ما") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "بازگشت") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Email, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text("با سازنده متن‌نگار در تماس باشید", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(24.dp))
            OutlinedCard {
                Text(email, modifier = Modifier.padding(16.dp), fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    clipboard.setText(AnnotatedString(email))
                    scope.launch { snackbarHost.showSnackbar("ایمیل کپی شد") }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.ContentCopy, null)
                Spacer(Modifier.width(8.dp))
                Text("کپی ایمیل")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
                    runCatching { context.startActivity(intent) }
                        .onFailure { scope.launch { snackbarHost.showSnackbar("برنامه ایمیل یافت نشد") } }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Email, null)
                Spacer(Modifier.width(8.dp))
                Text("ارسال ایمیل")
            }
            Spacer(Modifier.height(24.dp))
            Text("نسخه ${BuildConfig.VERSION_NAME}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}