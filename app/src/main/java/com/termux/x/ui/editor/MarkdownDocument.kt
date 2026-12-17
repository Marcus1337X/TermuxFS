package com.termux.x.ui.editor

import org.commonmark.ext.github.GitHubExtensions
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

internal class MarkdownDocument(
    val blocks: List<Element>,
    val anchors: Map<String, Int>,
    val headings: List<Element>,
)

private val extensions = GitHubExtensions.create().map {
    if (it is StrikethroughExtension) StrikethroughExtension.builder().requireTwoTildes(true).build() else it
}
private val parser = Parser.builder().extensions(extensions).build()
private val renderer = HtmlRenderer.builder().extensions(extensions).softbreak("<br>").build()
private val punctuation = Regex("[^\\p{L}\\p{N}\\p{M}_\\- ]")
private val fence = Regex("^ {0,3}(`{3,}|~{3,})(.*)$")
private val extraMarkup = Regex(""":[a-zA-Z0-9_+\-]+:|==[^=\n]+==|\^[^\s^]+\^|(?<!~)~[^\s~]+~(?!~)""")

private fun prepareBlocks(raw: String): String {
    val lines = raw.lines()
    return buildString {
        var delimiter = ""
        var i = 0
        if (lines.first().trimEnd() == "---") {
            val end = (1 until lines.size).firstOrNull { lines[it] == "---" || lines[it] == "..." }
            if (end != null && (1 until end).any { ':' in lines[it] }) {
                appendLine("<details><summary>元数据</summary><pre><code class=\"language-yaml\">")
                append(org.jsoup.nodes.Entities.escape(lines.subList(1, end).joinToString("\n")))
                appendLine("</code></pre></details>")
                appendLine()
                i = end + 1
            }
        }
        while (i < lines.size) {
            val line = lines[i++]
            val marker = fence.matchEntire(line)
            if (marker != null) {
                val run = marker.groupValues[1]
                if (delimiter.isEmpty()) delimiter = run
                else if (run.startsWith(delimiter) && marker.groupValues[2].isBlank()) delimiter = ""
            } else if (delimiter.isEmpty() && line.startsWith("$$")) {
                val end = if (line.length > 4 && line.trimEnd().endsWith("$$")) i - 1
                    else (i until lines.size).firstOrNull { lines[it].trim() == "$$" }
                if (end != null) {
                    val formula = lines.subList(i - 1, end + 1).joinToString("\n").trim().removeSurrounding("$$").trim()
                    appendLine()
                    appendLine("<pre><code class=\"language-math\">${org.jsoup.nodes.Entities.escape(formula)}</code></pre>")
                    appendLine()
                    i = end + 1
                    continue
                }
            }
            appendLine(line)
        }
    }
}

private fun enrichText(element: Element, emoji: Map<String, String>) {
    if (element.tagName() in setOf("code", "pre", "kbd", "samp")) return
    for (node in element.textNodes().toList()) {
        val text = node.wholeText
        var from = 0
        for (match in extraMarkup.findAll(text)) {
            val token = match.value
            val replacement = when (token.first()) {
                ':' -> TextNode(emoji[token.trim(':')] ?: continue)
                '=' -> Element("mark").text(token.drop(2).dropLast(2))
                '^' -> Element("sup").text(token.drop(1).dropLast(1))
                else -> Element("sub").text(token.drop(1).dropLast(1))
            }
            if (match.range.first > from) node.before(TextNode(text.substring(from, match.range.first)))
            node.before(replacement)
            from = match.range.last + 1
        }
        if (from > 0) node.text(text.substring(from))
    }
}

internal fun parseMarkdown(raw: String, emoji: Map<String, String> = emptyMap()): MarkdownDocument {
    val body = Jsoup.parseBodyFragment(renderer.render(parser.parse(prepareBlocks(raw)))).body()
    body.select("script,style,iframe,object,embed,svg,template").remove()
    for (node in body.childNodes().toList()) {
        if (node is TextNode && !node.isBlank) node.wrap("<p></p>")
    }
    val blocks = body.children().toList()
    val anchors = mutableMapOf<String, Int>()
    val headings = mutableListOf<Element>()
    blocks.forEachIndexed { index, block ->
        for (element in block.allElements) {
            enrichText(element, emoji)
            if (element.tagName() in listOf("h1","h2","h3","h4","h5","h6")) {
                if (element.id().isEmpty()) {
                    val base = element.text().lowercase().replace(punctuation, "").replace(' ', '-')
                    var slug = base
                    var suffix = 0
                    while (slug in anchors) slug = "$base-${++suffix}"
                    element.attr("id", slug)
                }
                headings.add(element)
            }
            if (element.id().isNotBlank()) anchors.putIfAbsent(element.id(), index)
            if (element.tagName() == "a" && element.hasAttr("name")) anchors.putIfAbsent(element.attr("name"), index)
        }
    }
    return MarkdownDocument(blocks, anchors, headings)
}
