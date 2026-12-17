package com.termux.x

import com.termux.x.ui.editor.parseMarkdown
import com.termux.x.ui.editor.previewText
import com.termux.x.ui.editor.startsPreviewBlock
import org.junit.Assert.*
import org.junit.Test

class MarkdownTest {
    @Test fun adjacentLinesStayInOneTextBlock() {
        val paragraph = parseMarkdown("**粗体文本**\n正常文本").blocks.single()
        val nodes = paragraph.childNodes()
        assertFalse(nodes.any { it.startsPreviewBlock() })
        val rendered = previewText(nodes) {}
        assertEquals("粗体文本\n正常文本", rendered.text)
        assertEquals(4, rendered.spanStyles.single().end)
    }

    @Test fun inlineStylesAndExplicitBreaksDoNotAddParagraphSpacing() {
        val doc = parseMarkdown("甲 ~~乙~~ *丙*  \r\n丁<br><br>戊\n\n下一段")
        assertEquals(2, doc.blocks.size)
        val nodes = doc.blocks.first().childNodes()
        assertFalse(nodes.any { it.startsPreviewBlock() })
        assertEquals("甲 乙 丙\n丁\n\n戊", previewText(nodes) {}.text)
    }

    @Test fun preservesLineBreaksWithoutChangingCodeOrParagraphs() {
        val doc = parseMarkdown("第一行\r\n**第二行**  \r\n第三行\n\n> 甲\n> 乙\n\n~~~\nA\nB\n~~~")
        assertEquals(3, doc.blocks.size)
        assertEquals(2, doc.blocks[0].select("br").size)
        assertEquals("第二行", doc.blocks[0].selectFirst("strong")?.text())
        assertEquals(1, doc.blocks[1].select("br").size)
        assertEquals("A\nB\n", doc.blocks[2].selectFirst("code")?.wholeText())
    }

    @Test fun documentLinksAndNestedFormatting() {
        val doc = parseMarkdown("""
            文档
            ====

            ## 章节
            ## 章节

            - [x] [**加粗**][ref]
              - ~~删除~~ **_强调_**

            [ref]: https://example.org
        """.trimIndent())
        assertEquals(listOf("文档", "章节", "章节-1"), doc.headings.map { it.id() })
        assertEquals(2, doc.anchors["章节-1"])
        val list = doc.blocks.last()
        assertEquals("https://example.org", list.selectFirst("a")?.attr("href"))
        assertEquals("加粗", list.selectFirst("a strong")?.text())
        assertNotNull(list.selectFirst("input[checked]"))
        assertEquals("删除", list.selectFirst("li li del")?.text())
        assertNotNull(list.selectFirst("li li strong em"))
    }

    @Test fun tablesAlertsFootnotesAndSafeHtml() {
        val doc = parseMarkdown("""
            | 项目 | 数量 |
            | :--- | ---: |
            | 一 | 1 |

            > [!NOTE]
            > 提示

            说明[^1]

            [^1]: 注释

            <script>alert(1)</script>
        """.trimIndent())
        assertEquals("right", doc.blocks.first().selectFirst("td:last-child")?.attr("align"))
        assertTrue(doc.blocks.any { it.hasClass("markdown-alert") })
        assertTrue(doc.blocks.any { it.text().contains("注释") })
        assertFalse(doc.blocks.any { it.tagName() == "script" })
    }

    @Test fun fencedTextAndMathStayLiteral() {
        val doc = parseMarkdown("""
            ~~~mermaid
            graph LR
            A --> B
            ~~~

            $$
            x^2 + y^2
            $$

            :wave: ==标记== H~2~O
        """.trimIndent(), mapOf("wave" to "👋"))
        assertTrue(doc.blocks[0].selectFirst("code")!!.wholeText().contains("A --> B"))
        assertEquals("x^2 + y^2", doc.blocks[1].selectFirst("code.language-math")?.text())
        assertTrue(doc.blocks[2].text().startsWith("👋"))
        assertEquals("标记", doc.blocks[2].selectFirst("mark")?.text())
        assertEquals("2", doc.blocks[2].selectFirst("sub")?.text())
    }
}
