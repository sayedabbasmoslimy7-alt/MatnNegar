package com.matnnegar.app

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

private fun isRtlLine(line: String): Boolean {
    for (char in line) {
        if (char.isWhitespace()) continue
        when (Character.getDirectionality(char)) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE -> return true
            Character.DIRECTIONALITY_LEFT_TO_RIGHT,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
            Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE -> return false
        }
    }
    return false
}

/**
 * Applies directional isolates per line and optionally adds a non-editable line-number gutter.
 * OffsetMapping keeps editor selections anchored to the original source text.
 */
class SyntaxLtrTransformation(
    private val codeRanges: List<Pair<Int, Int>>,
    private val showLineNumbers: Boolean = false,
    private val trailingBlankLines: Int = 0
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val output = StringBuilder()
        val mapping = IntArray(raw.length + 1)
        val digits = (raw.count { it == '\n' } + 1).toString().length
        var lineStart = 0
        var lineNumber = 1

        while (true) {
            val newline = raw.indexOf('\n', lineStart)
            val lineEnd = if (newline < 0) raw.length else newline
            val line = raw.substring(lineStart, lineEnd)
            val isCode = codeRanges.any { lineStart >= it.first && lineEnd <= it.second }
            val rtl = if (isCode) false else isRtlLine(line)
            val number = lineNumber.toString().padStart(digits, ' ')
            val sourceStartInOutput: Int

            if (rtl) {
                output.append('\u202B')
                if (showLineNumbers) output.append(number).append(" │ ")
                sourceStartInOutput = output.length
                output.append(line)
                output.append('\u202C')
            } else {
                output.append('\u202A')
                sourceStartInOutput = output.length
                output.append(line)
                output.append('\u202C')
                if (showLineNumbers) output.append('\u200F').append(" │ ").append(number)
            }

            for (index in lineStart..lineEnd) {
                mapping[index] = sourceStartInOutput + (index - lineStart)
            }
            if (newline < 0) break
            output.append('\n')
            lineStart = newline + 1
            lineNumber++
        }

        repeat(trailingBlankLines.coerceIn(0, 20)) { output.append('\n') }
        val transformed = AnnotatedString(output.toString())
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                mapping[offset.coerceIn(0, raw.length)]

            override fun transformedToOriginal(offset: Int): Int {
                val transformedOffset = offset.coerceIn(0, output.length)
                var best = 0
                for (index in mapping.indices) {
                    if (mapping[index] <= transformedOffset) best = index else break
                }
                return best
            }
        }
        return TransformedText(transformed, offsetMapping)
    }
}
