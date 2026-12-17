package com.termux.x

import com.termux.x.ui.editor.CodeLanguage
import com.termux.x.ui.editor.editorHighlighter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownHighlightTest {
    @Test fun headingLevelsAndTaskStatesHaveDistinctColors() {
        val headings = (1..6).map { "#".repeat(it) + " 标题" }
        val text = headings.joinToString("\n") + "\n- [ ] 未完成\n- [x] 已完成"
        val result = editorHighlighter.highlightBase(text, CodeLanguage.Markdown, false)
        fun colorOf(token: String) = result.spanStyles.single {
            text.substring(it.start, it.end) == token
        }.item.color
        assertEquals(6, headings.map(::colorOf).distinct().size)
        assertTrue(colorOf("[ ]") != colorOf("[x]"))
    }

    @Test fun fencedCodeKeepsDocumentOffsetsWhileTyping() {
        val input = "# 示例\n\n```kotlin\nval n = 42"
        for (text in listOf(input, "$input\n```\n[链接](https://example.org)")) {
            val result = editorHighlighter.highlightBase(text, CodeLanguage.Markdown)
            assertEquals(text, result.text)
            assertTrue(result.spanStyles.any {
                text.substring(it.start, it.end) == "42" && it.item.color == editorHighlighter.palette.number
            })
        }
    }
}
