package com.matnnegar.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

object FindReplaceEngine {
    fun compile(
        query: String,
        useRegex: Boolean,
        wholeWord: Boolean,
        caseSensitive: Boolean
    ): Regex? {
        if (query.isEmpty()) return null
        return runCatching {
            var expression = if (useRegex) query else Regex.escape(query)
            if (wholeWord) expression = "(?<![\\\\p{L}\\\\p{N}_])(?:$expression)(?![\\\\p{L}\\\\p{N}_])"
            Regex(expression, if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE))
        }.getOrNull()
    }

    fun replaceAll(source: String, pattern: Regex, replacement: String): String =
        pattern.replace(source) { replacement }
}

@Composable
fun FindReplaceDialog(
    source: String,
    onDismiss: () -> Unit,
    onSelect: (Int, Int) -> Unit,
    onReplace: (String) -> Unit
) {
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var useRegex by remember { mutableStateOf(false) }
    var wholeWord by remember { mutableStateOf(false) }
    var caseSensitive by remember { mutableStateOf(false) }
    var activeIndex by remember { mutableStateOf(0) }

    val pattern = remember(findText, useRegex, wholeWord, caseSensitive) {
        FindReplaceEngine.compile(findText, useRegex, wholeWord, caseSensitive)
    }
    val matchRanges = remember(pattern, source) { pattern?.findAll(source)?.map { it.range }.orEmpty().toList() }
    val matches = matchRanges.size
    val selectedIndex = activeIndex.coerceIn(0, (matches - 1).coerceAtLeast(0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("یافتن و جایگزینی") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    value = findText,
                    onValueChange = { findText = it; activeIndex = 0 },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("عبارت مورد جست‌وجو") }
                )
                TextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("جایگزین با") }
                )
                Text(
                    when {
                        findText.isEmpty() -> "عبارت جست‌وجو را وارد کنید."
                        pattern == null -> "عبارت منظم معتبر نیست."
                        else -> "$matches مورد پیدا شد."
                    },
                    color = if (pattern == null && findText.isNotEmpty()) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            if (matches > 0) {
                                activeIndex = (selectedIndex - 1 + matches) % matches
                                val range = matchRanges[activeIndex]
                                onSelect(range.first, range.last + 1)
                            }
                        },
                        enabled = matches > 0
                    ) { Text("قبلی") }
                    Text("${if (matches == 0) 0 else selectedIndex + 1} / $matches")
                    TextButton(
                        onClick = {
                            if (matches > 0) {
                                activeIndex = (selectedIndex + 1) % matches
                                val range = matchRanges[activeIndex]
                                onSelect(range.first, range.last + 1)
                            }
                        },
                        enabled = matches > 0
                    ) { Text("بعدی") }
                }
                Row {
                    Checkbox(checked = useRegex, onCheckedChange = { useRegex = it; activeIndex = 0 })
                    Text("Regex")
                }
                Row {
                    Checkbox(checked = wholeWord, onCheckedChange = { wholeWord = it; activeIndex = 0 })
                    Text("کلمه کامل")
                }
                Row {
                    Checkbox(checked = caseSensitive, onCheckedChange = { caseSensitive = it; activeIndex = 0 })
                    Text("حساس به بزرگی و کوچکی حروف")
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        val range = matchRanges.getOrNull(selectedIndex) ?: return@TextButton
                        val updated = source.substring(0, range.first) +
                            replaceText + source.substring(range.last + 1)
                        onReplace(updated)
                    },
                    enabled = matches > 0
                ) { Text("جایگزین") }
                TextButton(
                    onClick = {
                        val activePattern = pattern ?: return@TextButton
                        onReplace(FindReplaceEngine.replaceAll(source, activePattern, replaceText))
                    },
                    enabled = pattern != null && matches > 0
                ) { Text("جایگزینی همه") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}
