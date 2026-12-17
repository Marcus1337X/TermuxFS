package com.termux.x.ui.editor

import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue

internal data class EditorWindow(val start: Int, val end: Int) : OffsetMapping {
    override fun originalToTransformed(offset: Int) = offset.coerceIn(start, end) - start

    override fun transformedToOriginal(offset: Int) = start + offset

    fun inputValue(value: TextFieldValue): TextFieldValue {
        val range = value.composition ?: return value
        return if (range.min >= start && range.max <= end) value else value.copy(composition = null)
    }

    fun visibleRanges(matches: List<IntRange>): List<IntRange> = matches.map {
        originalToTransformed(it.first) until originalToTransformed(it.last + 1)
    }

    companion object {
        private const val SIDE_CHARS = 4096
        private const val SIDE_LINES = 160

        fun around(text: String, lines: IntArray, offset: Int, wordWrap: Boolean = true): EditorWindow {
            if (text.length <= 24_000 && lines.size <= 800) return EditorWindow(0, text.length)
            val center = offset.coerceIn(0, text.length)
            val line = lines.logicalLineAt(center)
            val lineStart = lines[(line - SIDE_LINES).coerceAtLeast(0)]
            val lineEnd = lines.getOrNull(maxOf(line + SIDE_LINES, SIDE_LINES * 2)) ?: text.length
            if (!wordWrap) return EditorWindow(lineStart, lineEnd)
            var start = maxOf(lineStart, center - SIDE_CHARS)
            var end = minOf(lineEnd, maxOf(center + SIDE_CHARS, SIDE_CHARS * 2))
            val first = lines.logicalLineAt(start)
            val last = lines.logicalLineAt(end)
            if (start != lines[first] && first < line && lines[first + 1] <= center - SIDE_CHARS / 2) start = lines[first + 1]
            if (last > line && lines[last] >= center + SIDE_CHARS / 2) end = lines[last]
            if (start > 0 && start < text.length && text[start].isLowSurrogate()) start--
            if (end < text.length && text[end].isLowSurrogate()) end++
            return EditorWindow(start, end)
        }
    }
}

internal fun IntArray.logicalLineAt(offset: Int): Int {
    val result = binarySearch(offset)
    return if (result >= 0) result else (-result - 2).coerceAtLeast(0)
}
