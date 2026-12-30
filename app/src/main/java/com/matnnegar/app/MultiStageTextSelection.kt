package com.matnnegar.app

import android.os.SystemClock
import java.text.BreakIterator
import java.util.Locale
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

@Composable
fun rememberMultiStageTextSelectionModifier(
    body: TextFieldValue,
    onBody: (TextFieldValue) -> Unit,
    textLayout: TextLayoutResult?,
    offsetMapping: OffsetMapping
): Modifier {
    val latestBody by rememberUpdatedState(body)
    val latestOnBody by rememberUpdatedState(onBody)
    val latestTextLayout by rememberUpdatedState(textLayout)
    val latestOffsetMapping by rememberUpdatedState(offsetMapping)

    return Modifier.pointerInput(body.text) {
        var tapCount = 0
        var lastTapTime = 0L
        var lastTapPosition = Offset.Zero
        var lastTapOffset = 0

        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Initial
            )
            val nowAtDown = SystemClock.uptimeMillis()
            val secondTapCandidate =
                tapCount == 1 &&
                    nowAtDown - lastTapTime <= viewConfiguration.doubleTapTimeoutMillis &&
                    (down.position - lastTapPosition).getDistance() <= viewConfiguration.touchSlop
            val anchorWord = if (secondTapCandidate) wordRangeAt(latestBody.text, lastTapOffset) else null

            var dragSelectionActive = false
            var movedBeyondSlop = false
            var released = false
            var releasePosition = down.position
            var releaseChange: PointerInputChange? = null

            while (!released) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    movedBeyondSlop = true
                    if (anchorWord != null) dragSelectionActive = true
                }
                if (dragSelectionActive) {
                    val text = latestBody.text
                    val layout = latestTextLayout
                    if (layout != null && text.isNotEmpty()) {
                        val transformed = layout.getOffsetForPosition(change.position)
                        val offset = latestOffsetMapping.transformedToOriginal(transformed)
                            .coerceIn(0, text.length)
                        val anchor = if (offset < lastTapOffset) anchorWord!!.end else anchorWord!!.start
                        val targetWord = wordRangeAt(text, offset)
                        val target = if (offset < lastTapOffset) targetWord.start else targetWord.end
                        latestOnBody(
                            latestBody.copy(
                                selection = TextRange(minOf(anchor, target), maxOf(anchor, target))
                            )
                        )
                    }
                    change.consume()
                }
                if (change.changedToUpIgnoreConsumed()) {
                    releasePosition = change.position
                    releaseChange = change
                    released = true
                }
            }

            if (dragSelectionActive) {
                tapCount = 0
            } else if (!movedBeyondSlop && released) {
                val now = SystemClock.uptimeMillis()
                val closeToPrevious =
                    (down.position - lastTapPosition).getDistance() <= viewConfiguration.touchSlop
                tapCount = if (
                    now - lastTapTime <= viewConfiguration.doubleTapTimeoutMillis && closeToPrevious
                ) tapCount + 1 else 1

                val layout = latestTextLayout
                val offset = if (layout != null) {
                    latestOffsetMapping.transformedToOriginal(
                        layout.getOffsetForPosition(releasePosition)
                    ).coerceIn(0, latestBody.text.length)
                } else {
                    latestBody.selection.start.coerceIn(0, latestBody.text.length)
                }
                lastTapTime = now
                lastTapPosition = down.position
                lastTapOffset = offset

                when (tapCount) {
                    3 -> {
                        releaseChange?.consume()
                        val text = latestBody.text
                        val lineStart = text.lastIndexOf('\n', offset - 1) + 1
                        val nextBreak = text.indexOf('\n', offset)
                        val lineEnd = if (nextBreak >= 0) nextBreak else text.length
                        latestOnBody(latestBody.copy(selection = TextRange(lineStart, lineEnd)))
                    }
                    4 -> {
                        releaseChange?.consume()
                        latestOnBody(latestBody.copy(selection = TextRange(0, latestBody.text.length)))
                        tapCount = 0
                    }
                }
            } else {
                tapCount = 0
            }
        }
    }
}

private fun wordRangeAt(text: String, offset: Int): TextRange {
    if (text.isEmpty()) return TextRange.Zero
    val probe = offset.coerceIn(0, text.length - 1)
    val iterator = BreakIterator.getWordInstance(Locale.ROOT)
    iterator.setText(text)
    var start = iterator.preceding((probe + 1).coerceAtMost(text.length))
    if (start == BreakIterator.DONE) start = 0
    var end = iterator.following(probe)
    if (end == BreakIterator.DONE) end = text.length
    if (start >= end) return TextRange(probe, (probe + 1).coerceAtMost(text.length))
    return TextRange(start, end)
}
