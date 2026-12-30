package com.matnnegar.app

import androidx.compose.ui.text.font.FontWeight

data class HeadingLine(
    val level: Int,
    val text: String,
    val lineStart: Int
)

fun parseHeading(line: String, lineStart: Int): HeadingLine? {
    val t = line.trimStart()
    if (!t.startsWith("#")) return null
    var level = 0
    while (level < t.length && t[level] == '#') level++
    if (level !in 1..6) return null
    if (level < t.length && t[level] != ' ' && t[level] != '\t') return null
    val text = t.substring(level).trimStart()
    if (text.isEmpty()) return null
    return HeadingLine(level, text, lineStart)
}

fun headingFontSizeSp(level: Int): Int = when (level) {
    1 -> 26
    2 -> 22
    3 -> 19
    4 -> 17
    5 -> 15
    else -> 14
}

fun headingFontWeight(level: Int): FontWeight = when (level) {
    1, 2 -> FontWeight.ExtraBold
    3, 4 -> FontWeight.Bold
    else -> FontWeight.SemiBold
}