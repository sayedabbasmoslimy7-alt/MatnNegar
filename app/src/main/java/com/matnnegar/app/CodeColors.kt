package com.matnnegar.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

@Composable
fun codeColorFor(type: TokenType): Color {
    return when (type) {
        TokenType.KEYWORD -> Color(0xFF8AA4FF)
        TokenType.STRING -> Color(0xFF7EE787)
        TokenType.COMMENT -> Color(0xFF8B949E)
        TokenType.NUMBER -> Color(0xFFFFB86C)
        TokenType.FUNCTION -> Color(0xFFE3B341)
        TokenType.OPERATOR -> Color(0xFFFF7B72)
        TokenType.TAG -> Color(0xFF79C0FF)
        TokenType.KEY -> Color(0xFF79C0FF)
        TokenType.PLAIN -> MaterialTheme.colorScheme.onSurface
    }
}

@Composable
fun colorizeCode(code: String, spec: LanguageSpec?): AnnotatedString {
    if (spec == null || code.isEmpty()) return AnnotatedString(code)
    val tokens = KeywordHighlighter.tokenize(code, spec)
    if (tokens.isEmpty()) return AnnotatedString(code)
    val colors = TokenType.values().associateWith { codeColorFor(it) }
    return buildAnnotatedString {
        var lastEnd = 0
        for (token in tokens) {
            if (token.start > lastEnd) {
                append(code.substring(lastEnd, token.start))
            }
            val color = colors[token.type] ?: MaterialTheme.colorScheme.onSurface
            pushStyle(SpanStyle(color = color, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium))
            append(token.text)
            pop()
            lastEnd = token.end
        }
        if (lastEnd < code.length) append(code.substring(lastEnd))
    }
}