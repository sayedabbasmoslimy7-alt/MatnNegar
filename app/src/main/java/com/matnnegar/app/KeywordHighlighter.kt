package com.matnnegar.app

enum class TokenType {
    KEYWORD,
    STRING,
    COMMENT,
    NUMBER,
    FUNCTION,
    OPERATOR,
    TAG,
    KEY,
    PLAIN
}

data class Token(
    val start: Int,
    val end: Int,
    val type: TokenType,
    val text: String
)

object KeywordHighlighter {

    fun tokenize(code: String, spec: LanguageSpec): List<Token> {
        if (code.isEmpty()) return emptyList()
        val tokens = mutableListOf<Token>()
        val n = code.length
        var i = 0

        while (i < n) {
            // کامنت خطی
            val lc = spec.lineComment
            if (lc != null && code.startsWith(lc, i)) {
                var end = code.indexOf('\n', i)
                if (end == -1) end = n
                tokens.add(Token(i, end, TokenType.COMMENT, code.substring(i, end)))
                i = end
                continue
            }

            // کامنت بلوکی
            val bcs = spec.blockCommentStart
            val bce = spec.blockCommentEnd
            if (bcs != null && bce != null && code.startsWith(bcs, i)) {
                val close = code.indexOf(bce, i + bcs.length)
                val end = if (close == -1) n else close + bce.length
                tokens.add(Token(i, end, TokenType.COMMENT, code.substring(i, end)))
                i = end
                continue
            }

            // رشته
            var matchedString = false
            for (delim in spec.stringDelimiters) {
                if (code.startsWith(delim, i)) {
                    var end = i + delim.length
                    var closed = false
                    while (end < n) {
                        if (code[end] == '\\' && end + 1 < n) {
                            end += 2
                            continue
                        }
                        if (code.startsWith(delim, end)) {
                            end += delim.length
                            closed = true
                            break
                        }
                        if (delim.length == 1 && code[end] == '\n') break
                        end++
                    }
                    if (!closed) end = minOf(end, n)
                    tokens.add(Token(i, end, TokenType.STRING, code.substring(i, end)))
                    i = end
                    matchedString = true
                    break
                }
            }
            if (matchedString) continue

            // تگ HTML/XML
            val tagPat = spec.tagPattern
            if (tagPat != null) {
                val m = tagPat.find(code, i)
                if (m != null && m.range.first == i) {
                    val end = m.range.last + 1
                    tokens.add(Token(i, end, TokenType.TAG, code.substring(i, end)))
                    i = end
                    continue
                }
            }

            // کلید (JSON/CSS/YAML)
            val keyPat = spec.keyPattern
            if (keyPat != null) {
                val m = keyPat.find(code, i)
                if (m != null && m.range.first == i) {
                    val end = m.range.last + 1
                    tokens.add(Token(i, end, TokenType.KEY, code.substring(i, end)))
                    i = end
                    continue
                }
            }

            // عدد
            val numMatch = spec.numberRegex.matchAt(code, i)
            if (numMatch != null) {
                val end = i + numMatch.value.length
                tokens.add(Token(i, end, TokenType.NUMBER, numMatch.value))
                i = end
                continue
            }

            // شناسه / کلیدواژه / تابع
            if (code[i].isLetter() || code[i] == '_') {
                var end = i + 1
                while (end < n && (code[end].isLetterOrDigit() || code[end] == '_')) end++
                val word = code.substring(i, end)
                val type = when {
                    word in spec.keywords -> TokenType.KEYWORD
                    spec.functionPattern != null && isFunctionAt(code, i, word, spec.functionPattern) -> TokenType.FUNCTION
                    else -> TokenType.PLAIN
                }
                if (type != TokenType.PLAIN) {
                    tokens.add(Token(i, end, type, word))
                }
                i = end
                continue
            }

            // عملگر
            if (spec.operatorChars.contains(code[i])) {
                var end = i + 1
                while (end < n && spec.operatorChars.contains(code[end])) end++
                tokens.add(Token(i, end, TokenType.OPERATOR, code.substring(i, end)))
                i = end
                continue
            }

            i++
        }

        return tokens
    }

    private fun isFunctionAt(code: String, start: Int, word: String, pattern: Regex): Boolean {
        val windowStart = maxOf(0, start - 20)
        val windowEnd = minOf(code.length, start + word.length + 20)
        val window = code.substring(windowStart, windowEnd)
        val relStart = start - windowStart
        val relEnd = relStart + word.length
        val matches = pattern.findAll(window)
        for (m in matches) {
            if (m.range.first == relStart && m.range.last + 1 == relEnd) return true
        }
        return false
    }
}