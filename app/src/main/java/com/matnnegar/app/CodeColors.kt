package com.matnnegar.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

private val colorKeyword = Color(0xFF8AA4FF)
private val colorString = Color(0xFF7EE787)
private val colorComment = Color(0xFF8B949E)
private val colorNumber = Color(0xFFFFB86C)
private val colorFunction = Color(0xFFE3B341)
private val colorOperator = Color(0xFFFF7B72)
private val colorTag = Color(0xFF79C0FF)
private val colorKey = Color(0xFF79C0FF)
private val colorPlain = Color(0xFFE0E6F2)

fun codeColorFor(type: TokenType): Color {
    return when (type) {
        TokenType.KEYWORD -> colorKeyword
        TokenType.STRING -> colorString
        TokenType.COMMENT -> colorComment
        TokenType.NUMBER -> colorNumber
        TokenType.FUNCTION -> colorFunction
        TokenType.OPERATOR -> colorOperator
        TokenType.TAG -> colorTag
        TokenType.KEY -> colorKey
        TokenType.PLAIN -> colorPlain
    }
}

fun colorizeCode(code: String, spec: LanguageSpec?): AnnotatedString {
    if (spec == null || code.isEmpty()) return AnnotatedString(code)
    val tokens = KeywordHighlighter.tokenize(code, spec)
    if (tokens.isEmpty()) return AnnotatedString(code)
    return buildAnnotatedString {
        var lastEnd = 0
        for (token in tokens) {
            if (token.start > lastEnd) {
                append(code.substring(lastEnd, token.start))
            }
            val color = codeColorFor(token.type)
            pushStyle(
                SpanStyle(
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium
                )
            )
            append(token.text)
            pop()
            lastEnd = token.end
        }
        if (lastEnd < code.length) append(code.substring(lastEnd))
    }
}