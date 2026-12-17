package com.termux.x.ui.editor

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.termux.x.Storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import kotlin.math.roundToInt

private val linkStyles = TextLinkStyles(pressedStyle = SpanStyle(background = EditorColors.AccentBlue.copy(alpha = 0.28f)))
private val strong = Color(0xFFE2E6F3)
private val line = Color(0xFF343B58)
private val codeGreen = Color(0xFF9ECE6A)
private val quoteGray = Color(0xFF565F89)

private class Page(val path: List<String>, val fragment: String? = null) {
    val scroll = LazyListState()
}

private val LazyListState.progress: Float
    get() {
        if (!canScrollForward) return if (layoutInfo.totalItemsCount == 0) 0f else 1f
        if (!canScrollBackward) return 0f
        val items = layoutInfo.visibleItemsInfo
        val first = items.firstOrNull() ?: return 0f
        val start = first.index + firstVisibleItemScrollOffset.toFloat() / first.size.coerceAtLeast(1)
        val last = items.last()
        val end = last.index + ((layoutInfo.viewportEndOffset - last.offset).toFloat() / last.size.coerceAtLeast(1)).coerceIn(0f, 1f)
        return (start / (layoutInfo.totalItemsCount - end + start).coerceAtLeast(0.001f)).coerceIn(0f, 0.99f)
    }

@Composable
internal fun MarkdownPreview(content: String, storage: Storage, path: List<String>, editorStyle: TextStyle, dirty: Boolean, onClose: () -> Unit) =
    CompositionLocalProvider(LocalIndication provides previewPress) {
        val context = LocalContext.current
        val history = remember(path) { mutableStateListOf(Page(path)) }
        val page = history.last()
        val scroll = page.scroll
        val scope = rememberCoroutineScope()
        val progress by remember(page) { derivedStateOf { (scroll.progress * 100).roundToInt() } }
        val emoji = remember { lazy {
            context.assets.open("emoji.txt").bufferedReader().useLines { lines ->
                lines.associate { it.substringBefore(' ') to it.substringAfter(' ') }
            }
        } }
        val directory = page.path.dropLast(1)
        var document by remember(page) { mutableStateOf<MarkdownDocument?>(null) }
        var error by remember(page) { mutableStateOf<String?>(null) }
        fun jump(doc: MarkdownDocument, id: String) {
            val target = if (id.isBlank()) 0 else doc.anchors[id] ?: doc.anchors[id.lowercase()]
            if (target == null) Toast.makeText(context, "未找到位置", Toast.LENGTH_SHORT).show()
            else scope.launch { scroll.scrollToItem(target) }
        }
        LaunchedEffect(page, content) {
            try {
                val doc = withContext(Dispatchers.IO) {
                    parseMarkdown(if (page.path == path) content else storage.read(page.path), emoji.value)
                }
                document = doc
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "无法预览"
            }
        }
        BackHandler { if (history.size > 1) history.removeAt(history.lastIndex) else onClose() }
        Column(Modifier.fillMaxSize().background(EditorColors.SurfaceContainer).statusBarsPadding().navigationBarsPadding()) {
            EditorTopHeader(page.path.last(), 0, 0, 0, dirty && page.path == path, "阅读进度 $progress%")
            Box(Modifier.weight(1f).fillMaxWidth().background(EditorColors.Background)) {
                val doc = document
                if (doc == null) {
                    Text(error ?: "加载中…", Modifier.align(Alignment.Center).padding(20.dp), color = EditorColors.TextMuted)
                } else {
                    LaunchedEffect(doc) {
                        if (scroll.firstVisibleItemIndex == 0 && scroll.firstVisibleItemScrollOffset == 0) {
                            page.fragment?.let { jump(doc, it) }
                        }
                    }
                    val reader = remember(doc) {
                        Reader(storage, directory, doc) { href ->
                            if (href.startsWith('#')) jump(doc, Uri.decode(href.drop(1)))
                            else if (!openMarkdownLink(context, href, directory) { target, anchor ->
                                if (target == page.path) jump(doc, anchor.orEmpty())
                                else if (CodeLanguageDetector.previewKind(target.last()) == EditorPreviewKind.Markdown) {
                                    history.add(Page(target, anchor))
                                } else Toast.makeText(context, "仅支持 Markdown 文档", Toast.LENGTH_SHORT).show()
                            }) Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
                        }
                    }
                    ProvideTextStyle(editorStyle) {
                        LazyColumn(
                            state = scroll, modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(doc.blocks) { block -> reader.Block(block) }
                        }
                    }
                    val alpha by animateFloatAsState(if (scroll.isScrollInProgress) 0.72f else 0f,
                        if (scroll.isScrollInProgress) tween(60) else tween(280, delayMillis = 450), label = "阅读滚动条")
                    Canvas(Modifier.align(Alignment.CenterEnd).width(2.dp).fillMaxHeight()) {
                        if (alpha == 0f || (!scroll.canScrollBackward && !scroll.canScrollForward)) return@Canvas
                        val info = scroll.layoutInfo
                        val total = info.visibleItemsInfo.sumOf { it.size.toLong() }.toFloat() /
                            info.visibleItemsInfo.size.coerceAtLeast(1) * info.totalItemsCount
                        val h = (size.height * size.height / total.coerceAtLeast(1f)).coerceAtLeast(24.dp.toPx()).coerceAtMost(size.height)
                        drawRoundRect(EditorColors.TextMuted.copy(alpha = alpha), Offset(0f, (size.height - h) * scroll.progress), Size(size.width, h))
                    }
                }
            }
            PreviewActions(onClose)
        }
    }

internal fun Node.startsPreviewBlock(): Boolean {
    if (this !is Element) return false
    return when (tagName()) {
        "br" -> false
        "img" -> true
        "del", "ins" -> selectFirst("img") != null
        else -> isBlock || selectFirst("img") != null
    }
}

internal fun previewText(nodes: List<Node>, open: (String) -> Unit): AnnotatedString = buildAnnotatedString {
    fun AnnotatedString.Builder.appendNode(node: Node, depth: Int = 0) {
        if (node is TextNode) {
            val text = node.wholeText
            append(if (node.previousSibling()?.nodeName() == "br") text.removePrefix("\n") else text)
            return
        }
        if (node !is Element || depth > 48) return
        val start = length
        when (node.tagName()) {
            "br" -> append("\n")
            "img" -> append(node.attr("alt"))
            "input" -> if (node.attr("type") == "checkbox") append(if (node.hasAttr("checked")) "☑ " else "☐ ")
            "code", "kbd" -> append(node.wholeText())
            else -> node.childNodes().forEach { appendNode(it, depth + 1) }
        }
        if (length == start) return
        val style = when (node.tagName()) {
            "strong", "b" -> SpanStyle(
                color = strong,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(strong, Offset(0.8f, 0f), 0.5f),
            )
            "i", "em" -> SpanStyle(textGeometricTransform = TextGeometricTransform(skewX = -0.2f))
            "s", "del", "strike" -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            "u", "ins" -> SpanStyle(textDecoration = TextDecoration.Underline)
            "sup", "sub" -> SpanStyle(fontSize = 0.78.em, baselineShift = if (node.tagName() == "sup") BaselineShift.Superscript else BaselineShift.Subscript)
            "mark" -> SpanStyle(color = strong, background = EditorColors.AccentAmber.copy(alpha = 0.28f))
            "code", "kbd" -> SpanStyle(color = codeGreen, background = EditorColors.SurfaceContainer)
            "a" -> {
                val href = node.attr("href")
                if (href.isBlank()) return
                addLink(LinkAnnotation.Clickable(href, linkStyles) { open(href) }, start, length)
                SpanStyle(color = EditorColors.AccentBlue)
            }
            else -> return
        }
        addStyle(style, start, length)
    }

    nodes.forEach { appendNode(it) }
}

private class Reader(val storage: Storage, val directory: List<String>, val doc: MarkdownDocument, val open: (String) -> Unit) {
    private fun rich(element: Element) = previewText(listOf(element), open)

    @Composable
    fun Block(e: Element, depth: Int = 0) {
        val tag = e.tagName()
        if (depth > 24) {
            Text(e.text())
            return
        }
        when (tag) {
            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                val level = tag.last().digitToInt()
                val scale = when (level) {
                    1 -> 1.2f
                    2 -> 1.12f
                    3 -> 1.06f
                    else -> 1f
                }
                val style = LocalTextStyle.current
                Column(Modifier.padding(top = if (e == doc.blocks.firstOrNull()) 0.dp else 8.dp)) {
                    Text(rich(e), fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale,
                        color = when (level) { 1 -> strong; 2 -> Color(0xFFD5DAED); else -> EditorColors.TextPrimary },
                        fontWeight = if (level <= 2) FontWeight.Bold else FontWeight.SemiBold)
                    if (level <= 2) Box(Modifier.padding(top = 7.dp).fillMaxWidth().height(1.dp).background(line))
                }
            }
            "hr" -> Box(Modifier.fillMaxWidth().height(1.dp).background(line))
            "pre" -> {
                val code = e.selectFirst("code") ?: e
                val lang = code.classNames().firstOrNull { it.startsWith("language-") }?.removePrefix("language-").orEmpty()
                CodeBlock(code.wholeText().removeSuffix("\n"), lang)
            }
            "table" -> Table(e)
            "ul", "ol" -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val start = e.attr("start").toIntOrNull() ?: 1
                e.children().forEachIndexed { i, item ->
                    val task = item.selectFirst("input[type=checkbox]")?.closest("li") == item
                    Row {
                        if (!task) Text(if (tag == "ol") "${start+i}. " else "• ", color = EditorColors.TextMuted)
                        Column(Modifier.weight(1f)) { Children(item, depth) }
                    }
                }
            }
            "blockquote", "div" -> {
                val accent = when (e.attr("data-alert-type")) {
                    "tip" -> codeGreen
                    "caution" -> EditorColors.DangerAccent
                    "warning" -> EditorColors.AccentAmber
                    "important" -> EditorColors.AccentPurple
                    "note" -> EditorColors.AccentBlue
                    else -> quoteGray
                }
                val quoted = tag == "blockquote" || e.hasClass("markdown-alert")
                Column(Modifier.drawBehind {
                    if (quoted) drawRect(accent, size = Size(3.dp.toPx(), size.height))
                }.padding(start = if (quoted) 12.dp else 0.dp)) { Children(e, depth) }
            }
            "details" -> {
                var expanded by remember(e) { mutableStateOf(e.hasAttr("open")) }
                Column {
                    Text((if (expanded) "▾ " else "▸ ") + (e.selectFirst("summary")?.text() ?: "详情"),
                        Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 6.dp), color = EditorColors.TextPrimary)
                    if (expanded) Children(e, depth)
                }
            }
            "summary" -> Unit
            "img" -> ImageBlock(e)
            "a" -> if (e.selectFirst("img") != null) Children(e, depth) else Text(rich(e))
            "p" -> if (e.text().equals("[TOC]", true)) {
                Column {
                    doc.headings.forEach { h ->
                        Text(h.text(), Modifier.fillMaxWidth().clickable { open("#" + h.id()) }
                            .padding(start = ((h.tagName().last().digitToInt()-1)*10).dp, top = 4.dp, bottom = 4.dp),
                            color = EditorColors.AccentBlue)
                    }
                }
            } else Children(e, depth)
            "section", "article", "main", "footer", "aside", "center", "header" -> Column { Children(e, depth) }
            else -> Text(rich(e))
        }
    }

    @Composable
    private fun ImageBlock(image: Element) {
        MarkdownImage(image.attr("src"), storage, directory, alt = image.attr("alt"))
    }

    @Composable
    private fun Children(e: Element, depth: Int) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            val pending = mutableListOf<Node>()
            for (node in e.childNodes() + listOf(null)) {
                if (node != null && !node.startsPreviewBlock()) {
                    pending += node
                    continue
                }
                if (pending.isNotEmpty()) {
                    val text = previewText(pending, open)
                    if (text.isNotBlank()) Text(text)
                    pending.clear()
                }
                if (node is Element) Block(node, depth + 1)
            }
        }
    }

    @Composable
    private fun Table(table: Element) {
        val rows = remember(table) { table.select("tr").map { it.children() } }
        val widths = remember(table) {
            List(rows.maxOfOrNull { it.size } ?: 0) { column ->
                (rows.maxOf { it.getOrNull(column)?.text()?.length ?: 0 } * 10 + 28).coerceIn(92, 256).dp
            }
        }
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            rows.forEach { cells ->
                Row(Modifier.height(IntrinsicSize.Min)) {
                    cells.forEachIndexed { col, cell ->
                        val header = cell.tagName() == "th"
                        Text(rich(cell), Modifier.width(widths[col]).fillMaxHeight()
                            .background(if (header) EditorColors.SurfaceContainer else Color.Transparent)
                            .border(0.5.dp, line).padding(9.dp),
                            color = if (header) strong else LocalTextStyle.current.color,
                            fontWeight = if (header) FontWeight.Bold else FontWeight.Normal,
                            textAlign = when (cell.attr("align")) { "center" -> TextAlign.Center; "right" -> TextAlign.End; else -> TextAlign.Start })
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(text: String, language: String) {
    val lang = language.lowercase()
    if (lang in setOf("mermaid", "math", "latex", "tex")) {
        DiagramPreview(text, math = lang != "mermaid")
        return
    }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val highlighted = remember(text, lang) {
        val extension = when (lang) {
            "javascript" -> "js"
            "typescript" -> "ts"
            "python" -> "py"
            "kotlin" -> "kt"
            "shell", "bash" -> "sh"
            else -> lang
        }
        previewHighlighter.highlight(text, CodeLanguageDetector.detect("a.$extension"))
    }
    Column(Modifier.fillMaxWidth().background(EditorColors.SurfaceContainer, RoundedCornerShape(8.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(language.ifEmpty { "代码" }, Modifier.weight(1f), fontSize = 12.sp, color = EditorColors.TextMuted)
            Text("复制", Modifier.clickable(role = Role.Button) {
                clipboard.setText(AnnotatedString(text))
                Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
            }.padding(horizontal = 10.dp, vertical = 5.dp), fontSize = 13.sp, color = EditorColors.AccentBlue)
        }
        Text(highlighted, Modifier.horizontalScroll(rememberScrollState()), color = EditorColors.TextPrimary)
    }
}
