package com.termux.x

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.termux.x.ui.editor.CachedSyntaxVisualTransformation
import com.termux.x.ui.editor.CodeLanguage
import com.termux.x.ui.editor.EditorWindow
import com.termux.x.ui.editor.SyntaxHighlightBaseCache
import com.termux.x.ui.editor.logicalLineAt
import org.junit.Assert.*
import org.junit.Test

class EditorWindowTest {
    @Test fun embeddedVideoCanBeTraversedWithoutChangingSourceOffsets() {
        val header = "<video src=\"data:video/mp4;base64,"
        val text = header + "A".repeat(3_314_837) + "\">\n</video>"
        val lines = intArrayOf(0, text.indexOf('\n') + 1)
        var window = EditorWindow.around(text, lines, 0)
        while (window.end < text.length) {
            val next = EditorWindow.around(text, lines, window.end - 500)
            assertTrue(next.start < window.end && next.end > window.end)
            assertTrue(next.end - next.start < 10_000)
            window = next
        }
        val match = text.lastIndexOf("</video>") until text.length
        val result = CachedSyntaxVisualTransformation(
            window, SyntaxHighlightBaseCache(), CodeLanguage.Html, true,
            listOf(0..4, match), 1, emptyList(),
        ).filter(AnnotatedString(text))
        assertTrue(result.text.text.endsWith("</video>"))
        val span = result.text.spanStyles.single()
        assertEquals(match.first, result.offsetMapping.transformedToOriginal(span.start))
        assertEquals(text.length, result.offsetMapping.transformedToOriginal(span.end))
        assertEquals(1, lines.logicalLineAt(match.first))
        assertEquals(0, result.offsetMapping.originalToTransformed(0))
    }

    @Test fun scrollingPastComposingTextCommitsOnlyTheImeComposition() {
        val value = TextFieldValue("abcdefghi", TextRange(7), TextRange(5, 7))
        assertSame(value, EditorWindow(3, 7).inputValue(value))
        for (window in listOf(EditorWindow(0, 5), EditorWindow(0, 6), EditorWindow(6, 9), EditorWindow(7, 9))) {
            assertEquals(value.copy(composition = null), window.inputValue(value))
        }
    }

    @Test fun initialWindowUsesTheSameBudgetAsTheMiddleOfALongLine() {
        val text = "x".repeat(100_000)
        val lines = intArrayOf(0)
        val initial = EditorWindow.around(text, lines, 0)
        val middle = EditorWindow.around(text, lines, 50_000)
        assertEquals(0, initial.start)
        assertEquals(middle.end - middle.start, initial.end)
    }

    @Test fun manyShortLinesCanScrollBackToStart() {
        val text = "a\n".repeat(100_000)
        val lines = IntArray(100_001) { it * 2 }
        var window = EditorWindow.around(text, lines, text.length)
        assertEquals(text.length, window.end)
        while (window.start > 0) {
            val previous = EditorWindow.around(text, lines, window.start + 20)
            assertTrue(previous.start < window.start && previous.end > window.start)
            assertEquals(0, previous.start % 2)
            window = previous
        }
    }

    @Test fun unwrappedWindowKeepsWholeLinesForHorizontalScrolling() {
        val row = "a".repeat(600) + "\n"
        val text = row.repeat(1000)
        val lines = IntArray(1001) { it * row.length }
        val window = EditorWindow.around(text, lines, lines[500] + 200, wordWrap = false)
        assertEquals(0, window.start % row.length)
        assertEquals(0, window.end % row.length)
        assertTrue(window.start < lines[450] && window.end > lines[550])
    }

    @Test fun windowDoesNotSplitSurrogatePairs() {
        val text = "a" + "🌙".repeat(20_000)
        val window = EditorWindow.around(text, intArrayOf(0), 20_000)
        assertFalse(text[window.start].isLowSurrogate())
        assertFalse(text[window.end].isLowSurrogate())
        for (offset in window.start..window.end) {
            assertEquals(offset, window.transformedToOriginal(window.originalToTransformed(offset)))
        }
    }
}
