package com.termux.x.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import java.util.Locale

enum class CodeLanguage(val displayName: String) {
    Kotlin("Kotlin"),
    Python("Python"),
    JavaScript("JS / TS"),
    Shell("Shell"),
    Json("JSON"),
    Html("HTML / XML"),
    Css("CSS"),
    Markdown("Markdown"),
    CLike("C / Java / Go"),
    Plain("纯文本"),
}

enum class EditorPreviewKind {
    None,
    Markdown,
    Html,
    JavaScript,
}

class EditorSyntaxPalette(
    val foreground: Color = EditorColors.TextPrimary,
    val cursor: Color = EditorColors.AccentBlue,
    val keyword: Color = EditorColors.AccentPurple,
    val stringLiteral: Color = Color(0xFF9ECE6A),
    val number: Color = EditorColors.AccentAmber,
    val comment: Color = Color(0xFF565F89),
    val type: Color = EditorColors.AccentAmber,
    val property: Color = EditorColors.AccentBlue,
    val function: Color = Color.Unspecified,
    val accent: Color = EditorColors.DangerAccent,
    val strong: Color = EditorColors.AccentAmber,
    val inlineCode: Color = EditorColors.AccentBlue,
) {
    val rainbow = listOf(number, keyword, property, stringLiteral)
    val headings = listOf(accent, strong, stringLiteral, inlineCode, property, keyword)
}

internal val previewHighlighter = CodeSyntaxHighlighter(EditorSyntaxPalette())

internal val editorHighlighter = CodeSyntaxHighlighter(
    EditorSyntaxPalette(
        foreground = Color(0xFFC0CAF5),
        cursor = Color(0xFFC0CAF5),
        keyword = Color(0xFFD5A0FF),
        stringLiteral = Color(0xFF98FF68),
        number = Color(0xFFFFBF33),
        comment = Color(0xFF8993A5),
        type = Color(0xFF20DFC8),
        property = Color(0xFF70C8FF),
        function = Color(0xFF64FFDF),
        accent = Color(0xFFFF738D),
        strong = Color(0xFFFFDA66),
        inlineCode = Color(0xFF64FFDF),
    ),
)

data class EditorSearchOptions(
    val caseSensitive: Boolean = false,
    val wholeWord: Boolean = false,
    val regex: Boolean = false,
)

object CodeLanguageDetector {
    fun detect(fileName: String): CodeLanguage {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return when (ext) {
            "kt", "kts" -> CodeLanguage.Kotlin
            "py", "pyw" -> CodeLanguage.Python
            "js", "mjs", "cjs", "ts", "tsx", "jsx" -> CodeLanguage.JavaScript
            "sh", "bash", "zsh", "fish", "env", "conf", "info" -> CodeLanguage.Shell
            "json", "jsonc" -> CodeLanguage.Json
            "html", "htm", "xml", "svg" -> CodeLanguage.Html
            "css", "scss", "less" -> CodeLanguage.Css
            "md", "markdown" -> CodeLanguage.Markdown
            "c", "h", "cpp", "hpp", "cc", "java", "go", "rs", "dart", "swift", "gradle" -> CodeLanguage.CLike
            else -> CodeLanguage.Plain
        }
    }

    fun previewKind(fileName: String): EditorPreviewKind {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "md", "markdown" -> EditorPreviewKind.Markdown
            "html", "htm" -> EditorPreviewKind.Html
            "js", "mjs" -> EditorPreviewKind.JavaScript
            else -> EditorPreviewKind.None
        }
    }
}

private val KOTLIN_KEYWORDS = setOf(
    "package", "import", "class", "interface", "object", "fun", "val", "var",
    "if", "else", "when", "for", "while", "do", "return", "break", "continue",
    "try", "catch", "finally", "throw", "in", "is", "as", "null", "true", "false",
    "private", "public", "internal", "protected", "override", "open", "data",
    "enum", "sealed", "companion", "suspend", "inline", "const", "this", "super",
)

private val PYTHON_KEYWORDS = setOf(
    "def", "class", "import", "from", "as", "if", "elif", "else", "for", "while",
    "in", "not", "and", "or", "is", "return", "yield", "break", "continue", "pass",
    "try", "except", "finally", "raise", "with", "lambda", "True", "False", "None",
    "async", "await", "global", "nonlocal", "del", "assert",
)

private val JS_KEYWORDS = setOf(
    "const", "let", "var", "function", "return", "if", "else", "switch", "case",
    "default", "for", "while", "do", "break", "continue", "try", "catch", "finally",
    "throw", "new", "class", "extends", "super", "this", "import", "export", "from",
    "async", "await", "typeof", "instanceof", "true", "false", "null", "undefined",
    "interface", "type", "enum", "public", "private", "readonly",
)

private val SHELL_KEYWORDS = setOf(
    "if", "then", "else", "elif", "fi", "for", "do", "done", "while", "until",
    "case", "esac", "in", "function", "return", "exit", "export", "local", "set",
    "echo", "cd", "pwd", "ls", "cat", "grep", "awk", "sed", "chmod", "chown",
    "mkdir", "rm", "cp", "mv", "pkg", "apt", "git", "python", "python3", "node",
)

private val CLIKE_KEYWORDS = setOf(
    "int", "long", "float", "double", "char", "void", "bool", "boolean", "string",
    "struct", "class", "enum", "interface", "public", "private", "protected", "static",
    "final", "const", "return", "if", "else", "switch", "case", "for", "while", "do",
    "break", "continue", "try", "catch", "throw", "new", "import", "package", "func",
    "fn", "let", "mut", "pub", "impl", "match", "true", "false", "null", "nullptr",
)

private val CSS_KEYWORDS = setOf(
    "color", "background", "margin", "padding", "border", "display", "flex", "grid",
    "width", "height", "position", "top", "left", "right", "bottom", "font", "radius",
    "align", "justify", "overflow", "solid", "none", "auto", "important", "media",
)

fun keywordsForLanguage(language: CodeLanguage): Set<String> = when (language) {
    CodeLanguage.Kotlin -> KOTLIN_KEYWORDS
    CodeLanguage.Python -> PYTHON_KEYWORDS
    CodeLanguage.JavaScript -> JS_KEYWORDS
    CodeLanguage.Shell -> SHELL_KEYWORDS
    CodeLanguage.CLike -> CLIKE_KEYWORDS
    CodeLanguage.Css -> CSS_KEYWORDS
    CodeLanguage.Json -> setOf("true", "false", "null")
    else -> emptySet()
}

private class KeywordLookup(keywords: Set<String>) {
    private val maxLen: Int = keywords.maxOfOrNull { it.length } ?: 0
    private val minLen: Int = keywords.minOfOrNull { it.length } ?: Int.MAX_VALUE
    private val buckets: Array<Array<String>?> = arrayOfNulls(128)

    init {
        val grouped = HashMap<Int, ArrayList<String>>()
        for (kw in keywords) {
            if (kw.isEmpty()) continue
            val c = kw[0].code
            if (c < 128) {
                grouped.getOrPut(c) { ArrayList(4) }.add(kw)
            }
        }
        for ((k, list) in grouped) {
            buckets[k] = list.toTypedArray()
        }
    }

    fun matches(text: String, start: Int, end: Int): Boolean {
        val len = end - start
        if (len < minLen || len > maxLen) return false
        val first = text[start].code
        if (first >= 128) return false
        val list = buckets[first] ?: return false
        for (kw in list) {
            if (kw.length == len && text.regionMatches(start, kw, 0, len, ignoreCase = false)) {
                return true
            }
        }
        return false
    }
}

private val KOTLIN_KW_LOOKUP = KeywordLookup(KOTLIN_KEYWORDS)
private val PYTHON_KW_LOOKUP = KeywordLookup(PYTHON_KEYWORDS)
private val JS_KW_LOOKUP = KeywordLookup(JS_KEYWORDS)
private val SHELL_KW_LOOKUP = KeywordLookup(SHELL_KEYWORDS)
private val CLIKE_KW_LOOKUP = KeywordLookup(CLIKE_KEYWORDS)
private val CSS_KW_LOOKUP = KeywordLookup(CSS_KEYWORDS)
private val EMPTY_KW_LOOKUP = KeywordLookup(emptySet())

private fun keywordLookupFor(language: CodeLanguage): KeywordLookup = when (language) {
    CodeLanguage.Kotlin -> KOTLIN_KW_LOOKUP
    CodeLanguage.Python -> PYTHON_KW_LOOKUP
    CodeLanguage.JavaScript -> JS_KW_LOOKUP
    CodeLanguage.Shell -> SHELL_KW_LOOKUP
    CodeLanguage.CLike -> CLIKE_KW_LOOKUP
    CodeLanguage.Css -> CSS_KW_LOOKUP
    else -> EMPTY_KW_LOOKUP
}

private const val MAX_HIGHLIGHT_CHARS = 120_000
private const val COUNT_LIMIT = 999

class CodeSyntaxHighlighter(val palette: EditorSyntaxPalette) {

    private val STYLE_COMMENT = SpanStyle(color = palette.comment)
    private val quote = SpanStyle(color = palette.property, fontStyle = FontStyle.Italic)
    private val STYLE_STRING = SpanStyle(color = palette.stringLiteral)
    private val STYLE_NUMBER = SpanStyle(color = palette.number)
    private val STYLE_KEYWORD = SpanStyle(color = palette.keyword)
    private val STYLE_KEYWORD_MEDIUM = SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium)
    private val headings = palette.headings.map { SpanStyle(color = it, fontWeight = FontWeight.SemiBold) }
    private val STYLE_TYPE = SpanStyle(color = palette.type)
    private val STYLE_TYPE_MEDIUM = SpanStyle(color = palette.type, fontWeight = FontWeight.Medium)
    private val strong = SpanStyle(color = palette.strong, fontWeight = FontWeight.Bold)
    private val STYLE_PROPERTY = SpanStyle(color = palette.property)
    private val functionName = SpanStyle(color = palette.function)
    private val STYLE_FOLD = SpanStyle(color = palette.keyword, fontWeight = FontWeight.Bold)
    private val STYLE_SELECTION_MATCH = SpanStyle(background = Color(0x337AA2F7))
    private val STYLE_SEARCH_MATCH = SpanStyle(background = Color(0x4D7AA2F7))
    private val STYLE_SEARCH_ACTIVE = SpanStyle(
        background = Color(0xCC7AA2F7),
        color = Color(0xFF1A1B26),
        fontWeight = FontWeight.SemiBold,
    )
    private val STYLE_RAINBOW: Array<SpanStyle> = palette.rainbow
        .map { SpanStyle(color = it) }
        .toTypedArray()

    private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'

    fun findMatches(
        text: String,
        query: String,
        options: EditorSearchOptions = EditorSearchOptions(),
    ): List<IntRange> {
        if (query.isEmpty() || text.isEmpty()) return emptyList()
        val results = mutableListOf<IntRange>()
        if (options.regex) {
            val regex = runCatching {
                val pattern = if (options.wholeWord) "\\b(?:$query)\\b" else query
                val opts = if (options.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                Regex(pattern, opts)
            }.getOrNull() ?: return emptyList()
            var match = regex.find(text, 0)
            while (match != null) {
                val range = match.range
                if (!range.isEmpty()) {
                    results += range
                    if (results.size >= COUNT_LIMIT) break
                }
                val nextIndex = if (range.isEmpty()) match.range.first + 1 else range.last + 1
                if (nextIndex > text.length) break
                match = regex.find(text, nextIndex)
            }
            return results
        }

        var startIndex = 0
        val ignoreCase = !options.caseSensitive
        while (startIndex <= text.length - query.length) {
            val found = text.indexOf(query, startIndex = startIndex, ignoreCase = ignoreCase)
            if (found < 0) break
            val endExclusive = found + query.length
            val wholeOk = if (!options.wholeWord) {
                true
            } else {
                val leftOk = found == 0 || !isWordChar(text[found - 1])
                val rightOk = endExclusive >= text.length || !isWordChar(text[endExclusive])
                leftOk && rightOk
            }
            if (wholeOk) {
                results += found until endExclusive
                if (results.size >= COUNT_LIMIT) break
            }
            startIndex = found + if (wholeOk) query.length.coerceAtLeast(1) else 1
        }
        return results
    }

    fun replaceMatchAt(
        text: String,
        range: IntRange,
        replacement: String,
        options: EditorSearchOptions,
        query: String,
    ): Pair<String, Int> {
        if (range.first < 0 || range.last >= text.length || range.first > range.last) {
            return text to range.first.coerceIn(0, text.length)
        }
        val actualReplacement = if (options.regex) {
            runCatching {
                val opts = if (options.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                val regex = Regex(query, opts)
                val snippet = text.substring(range.first, range.last + 1)
                regex.replaceFirst(snippet, replacement)
            }.getOrElse { replacement }
        } else {
            replacement
        }
        val updated = text.substring(0, range.first) + actualReplacement + text.substring(range.last + 1)
        return updated to (range.first + actualReplacement.length)
    }

    fun replaceAllMatches(
        text: String,
        matches: List<IntRange>,
        replacement: String,
        options: EditorSearchOptions,
        query: String,
    ): String {
        if (matches.isEmpty()) return text
        if (options.regex) {
            return runCatching {
                val pattern = if (options.wholeWord) "\\b(?:$query)\\b" else query
                val opts = if (options.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
                Regex(pattern, opts).replace(text, replacement)
            }.getOrElse { text }
        }
        val sb = StringBuilder(text.length)
        var cursor = 0
        for (range in matches) {
            if (range.first < cursor || range.last >= text.length) continue
            sb.append(text, cursor, range.first)
            sb.append(replacement)
            cursor = range.last + 1
        }
        sb.append(text, cursor, text.length)
        return sb.toString()
    }

    fun findSelectionMatches(text: String, selection: TextRange): List<IntRange> {
        if (selection.collapsed) return emptyList()
        val start = selection.min.coerceIn(0, text.length)
        val end = selection.max.coerceIn(start, text.length)
        val len = end - start
        if (len !in 2..64) return emptyList()
        val token = text.substring(start, end)
        if (token.any { it == '\n' || it == '\r' } || token.isBlank()) return emptyList()
        val trimmed = token.trim()
        if (trimmed.length < 2) return emptyList()

        val results = mutableListOf<IntRange>()
        var idx = 0
        val limit = text.length.coerceAtMost(MAX_HIGHLIGHT_CHARS)
        while (idx <= limit - trimmed.length) {
            val found = text.indexOf(trimmed, startIndex = idx, ignoreCase = false)
            if (found < 0 || found >= limit) break
            if (found != start || found + trimmed.length != end) {
                results += found until (found + trimmed.length)
                if (results.size >= 200) break
            }
            idx = found + trimmed.length
        }
        return results
    }

    fun highlightBase(
        text: String,
        language: CodeLanguage,
        rainbowBrackets: Boolean = true,
    ): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")
        return buildAnnotatedString {
            append(text)
            if (text.length <= MAX_HIGHLIGHT_CHARS) {
                when (language) {
                    CodeLanguage.Plain -> {
                        if (rainbowBrackets) applyRainbowBrackets(text, language)
                    }
                    CodeLanguage.Markdown -> highlightMarkdown(text, rainbowBrackets)
                    CodeLanguage.Html -> {
                        highlightHtml(text)
                        if (rainbowBrackets) applyRainbowBrackets(text, language)
                    }
                    CodeLanguage.Json -> {
                        highlightJson(text, rainbowBrackets)
                    }
                    else -> {
                        highlightCode(text, language, rainbowBrackets)
                    }
                }
            }

            var markerIdx = text.indexOf(EditorFoldEngine.FOLD_MARKER)
            while (markerIdx >= 0) {
                addStyle(STYLE_FOLD, markerIdx, markerIdx + EditorFoldEngine.FOLD_MARKER.length)
                markerIdx = text.indexOf(EditorFoldEngine.FOLD_MARKER, markerIdx + EditorFoldEngine.FOLD_MARKER.length)
            }
        }
    }

    fun overlayDecorations(
        base: AnnotatedString,
        searchMatches: List<IntRange> = emptyList(),
        activeMatchIndex: Int = -1,
        selectionMatches: List<IntRange> = emptyList(),
    ): AnnotatedString {
        if (searchMatches.isEmpty() && selectionMatches.isEmpty()) {
            return base
        }
        val len = base.length
        return buildAnnotatedString {
            append(base)
            for (range in selectionMatches) {
                val s = range.first.coerceIn(0, len)
                val e = (range.last + 1).coerceIn(s, len)
                if (e > s) {
                    addStyle(STYLE_SELECTION_MATCH, s, e)
                }
            }
            for (i in searchMatches.indices) {
                val range = searchMatches[i]
                val start = range.first.coerceIn(0, len)
                val end = (range.last + 1).coerceIn(start, len)
                if (end > start) {
                    addStyle(if (i == activeMatchIndex) STYLE_SEARCH_ACTIVE else STYLE_SEARCH_MATCH, start, end)
                }
            }
        }
    }

    private fun AnnotatedString.Builder.applyRainbowBrackets(text: String, language: CodeLanguage) {
        val styles = STYLE_RAINBOW
        val colorCount = styles.size
        if (colorCount == 0) return
        val hasHashComment = language == CodeLanguage.Python || language == CodeLanguage.Shell
        val hasSlashComment = language != CodeLanguage.Python && language != CodeLanguage.Shell &&
            language != CodeLanguage.Markdown && language != CodeLanguage.Html
        var stackChar = CharArray(32)
        var stackColor = IntArray(32)
        var stackTop = 0
        val len = text.length
        var i = 0
        while (i < len) {
            val c = text[i]
            if (hasHashComment && c == '#') {
                while (i < len && text[i] != '\n') i++
                continue
            }
            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '/') {
                while (i < len && text[i] != '\n') i++
                continue
            }
            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '*') {
                i += 2
                while (i + 1 < len && !(text[i] == '*' && text[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(len)
                continue
            }
            if (c == '"' || c == '\'' || c == '`') {
                i++
                while (i < len && text[i] != c) {
                    if (text[i] == '\\' && i + 1 < len) i += 2 else i++
                }
                if (i < len) i++
                continue
            }
            when (c) {
                '(', '[', '{' -> {
                    val colorIndex = stackTop % colorCount
                    addStyle(styles[colorIndex], i, i + 1)
                    if (stackTop == stackChar.size) {
                        stackChar = stackChar.copyOf(stackTop * 2)
                        stackColor = stackColor.copyOf(stackTop * 2)
                    }
                    stackChar[stackTop] = c
                    stackColor[stackTop] = colorIndex
                    stackTop++
                }
                ')', ']', '}' -> {
                    val matchOpen = when (c) {
                        ')' -> '('
                        ']' -> '['
                        else -> '{'
                    }
                    for (k in stackTop - 1 downTo 0) {
                        if (stackChar[k] == matchOpen) {
                            addStyle(styles[stackColor[k]], i, i + 1)
                            stackTop = k
                            break
                        }
                    }
                }
            }
            i++
        }
    }

    fun highlight(
        text: String,
        language: CodeLanguage,
        searchMatches: List<IntRange> = emptyList(),
        activeMatchIndex: Int = -1,
    ): AnnotatedString {
        val base = highlightBase(text, language, rainbowBrackets = true)
        return overlayDecorations(base, searchMatches = searchMatches, activeMatchIndex = activeMatchIndex)
    }

    private fun AnnotatedString.Builder.highlightCode(
        text: String,
        language: CodeLanguage,
        rainbowBrackets: Boolean,
    ) {
        val kwLookup = keywordLookupFor(language)
        val hasHashComment = language == CodeLanguage.Python || language == CodeLanguage.Shell
        val hasSlashComment = language != CodeLanguage.Python && language != CodeLanguage.Shell
        val styles = STYLE_RAINBOW
        val colorCount = styles.size
        var stackChar = if (rainbowBrackets) CharArray(32) else null
        var stackColor = if (rainbowBrackets) IntArray(32) else null
        var stackTop = 0
        val len = text.length
        var i = 0

        while (i < len) {
            val c = text[i]

            if (hasHashComment && c == '#') {
                val start = i
                while (i < len && text[i] != '\n') i++
                addStyle(STYLE_COMMENT, start, i)
                continue
            }
            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '/') {
                val start = i
                while (i < len && text[i] != '\n') i++
                addStyle(STYLE_COMMENT, start, i)
                continue
            }

            if (hasSlashComment && c == '/' && i + 1 < len && text[i + 1] == '*') {
                val start = i
                i += 2
                while (i + 1 < len && !(text[i] == '*' && text[i + 1] == '/')) i++
                i = (i + 2).coerceAtMost(len)
                addStyle(STYLE_COMMENT, start, i)
                continue
            }

            if ((c == '"' || c == '\'') && i + 2 < len && text[i + 1] == c && text[i + 2] == c) {
                val start = i
                i += 3
                while (i + 2 < len && !(text[i] == c && text[i + 1] == c && text[i + 2] == c)) i++
                i = (i + 3).coerceAtMost(len)
                addStyle(STYLE_STRING, start, i)
                continue
            }

            if (c == '"' || c == '\'' || c == '`') {
                val quote = c
                val start = i
                i++
                while (i < len) {
                    val ch = text[i]
                    if (ch == '\\' && i + 1 < len) {
                        i += 2
                        continue
                    }
                    if (ch == quote) {
                        i++
                        break
                    }
                    if (ch == '\n' && quote != '`') break
                    i++
                }
                addStyle(STYLE_STRING, start, i)
                continue
            }

            if (rainbowBrackets && colorCount > 0) {
                when (c) {
                    '(', '[', '{' -> {
                        val colorIndex = stackTop % colorCount
                        addStyle(styles[colorIndex], i, i + 1)
                        var sc = stackChar!!
                        var scol = stackColor!!
                        if (stackTop == sc.size) {
                            sc = sc.copyOf(stackTop * 2).also { stackChar = it }
                            scol = scol.copyOf(stackTop * 2).also { stackColor = it }
                        }
                        sc[stackTop] = c
                        scol[stackTop] = colorIndex
                        stackTop++
                        i++
                        continue
                    }
                    ')', ']', '}' -> {
                        val matchOpen = when (c) {
                            ')' -> '('
                            ']' -> '['
                            else -> '{'
                        }
                        val sc = stackChar!!
                        val scol = stackColor!!
                        for (k in stackTop - 1 downTo 0) {
                            if (sc[k] == matchOpen) {
                                addStyle(styles[scol[k]], i, i + 1)
                                stackTop = k
                                break
                            }
                        }
                        i++
                        continue
                    }
                }
            }

            if (language == CodeLanguage.Shell && c == '$') {
                val start = i
                i++
                if (i < len && text[i] == '{') {
                    while (i < len && text[i] != '}') i++
                    if (i < len) i++
                } else {
                    while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                }
                addStyle(STYLE_NUMBER, start, i)
                continue
            }

            if (c == '@' && i + 1 < len && text[i + 1].isLetter()) {
                val start = i
                i++
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                addStyle(STYLE_TYPE, start, i)
                continue
            }

            if (c.isDigit() && (i == 0 || !text[i - 1].isLetterOrDigit() && text[i - 1] != '_')) {
                val start = i
                if (c == '0' && i + 1 < len && (text[i + 1] == 'x' || text[i + 1] == 'X')) {
                    i += 2
                    while (i < len && (text[i].isDigit() || text[i] in 'a'..'f' || text[i] in 'A'..'F' || text[i] == '_')) i++
                } else {
                    while (i < len && (text[i].isDigit() || text[i] == '.' || text[i] == '_' || text[i] == 'L' || text[i] == 'f')) i++
                }
                addStyle(STYLE_NUMBER, start, i)
                continue
            }

            if (c.isLetter() || c == '_') {
                val start = i
                i++
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                if (kwLookup.matches(text, start, i)) {
                    addStyle(STYLE_KEYWORD_MEDIUM, start, i)
                } else if (palette.function != Color.Unspecified && i < len && text[i] == '(') {
                    addStyle(functionName, start, i)
                } else if (c.isUpperCase()) {
                    var hasLower = false
                    for (k in start + 1 until i) {
                        if (text[k].isLowerCase()) {
                            hasLower = true
                            break
                        }
                    }
                    if (hasLower) addStyle(STYLE_TYPE, start, i)
                }
                continue
            }

            i++
        }
    }

    private fun AnnotatedString.Builder.highlightJson(text: String, rainbowBrackets: Boolean) {
        val len = text.length
        val styles = STYLE_RAINBOW
        val colorCount = styles.size
        var stackChar = if (rainbowBrackets) CharArray(32) else null
        var stackColor = if (rainbowBrackets) IntArray(32) else null
        var stackTop = 0
        var i = 0
        while (i < len) {
            val c = text[i]
            if (c == '"') {
                val start = i
                i++
                while (i < len) {
                    if (text[i] == '\\' && i + 1 < len) {
                        i += 2
                        continue
                    }
                    if (text[i] == '"') {
                        i++
                        break
                    }
                    if (text[i] == '\n') break
                    i++
                }
                var look = i
                while (look < len && (text[look] == ' ' || text[look] == '\t')) look++
                val isKey = look < len && text[look] == ':'
                addStyle(if (isKey) STYLE_TYPE else STYLE_STRING, start, i)
                continue
            }
            if (rainbowBrackets && colorCount > 0) {
                when (c) {
                    '[', '{' -> {
                        val colorIndex = stackTop % colorCount
                        addStyle(styles[colorIndex], i, i + 1)
                        var sc = stackChar!!
                        var scol = stackColor!!
                        if (stackTop == sc.size) {
                            sc = sc.copyOf(stackTop * 2).also { stackChar = it }
                            scol = scol.copyOf(stackTop * 2).also { stackColor = it }
                        }
                        sc[stackTop] = c
                        scol[stackTop] = colorIndex
                        stackTop++
                        i++
                        continue
                    }
                    ']', '}' -> {
                        val matchOpen = if (c == ']') '[' else '{'
                        val sc = stackChar!!
                        val scol = stackColor!!
                        for (k in stackTop - 1 downTo 0) {
                            if (sc[k] == matchOpen) {
                                addStyle(styles[scol[k]], i, i + 1)
                                stackTop = k
                                break
                            }
                        }
                        i++
                        continue
                    }
                }
            }
            if (c.isDigit() || (c == '-' && i + 1 < len && text[i + 1].isDigit())) {
                val start = i
                i++
                while (i < len && (text[i].isDigit() || text[i] in ".eE+-")) i++
                addStyle(STYLE_NUMBER, start, i)
                continue
            }
            if (c.isLetter()) {
                val start = i
                i++
                while (i < len && text[i].isLetter()) i++
                val wLen = i - start
                if ((wLen == 4 && (text.regionMatches(start, "true", 0, 4) || text.regionMatches(start, "null", 0, 4))) ||
                    (wLen == 5 && text.regionMatches(start, "false", 0, 5))
                ) {
                    addStyle(STYLE_KEYWORD, start, i)
                }
                continue
            }
            i++
        }
    }

    private fun AnnotatedString.Builder.highlightHtml(text: String) {
        val len = text.length
        var i = 0
        while (i < len) {
            if (text[i] == '<') {

                if (i + 3 < len && text.startsWith("<!--", i)) {
                    val start = i
                    val endIdx = text.indexOf("-->", i + 4)
                    i = if (endIdx >= 0) endIdx + 3 else len
                    addStyle(STYLE_COMMENT, start, i)
                    continue
                }
                val tagStart = i
                i++
                if (i < len && (text[i] == '/' || text[i] == '!')) i++
                val nameStart = i
                while (i < len && (text[i].isLetterOrDigit() || text[i] == '-' || text[i] == ':')) i++
                if (i > nameStart) {
                    addStyle(STYLE_TYPE_MEDIUM, tagStart, i)
                }
                while (i < len && text[i] != '>') {
                    val ch = text[i]
                    if (ch == '"' || ch == '\'') {
                        val s = i
                        i++
                        while (i < len && text[i] != ch) i++
                        if (i < len) i++
                        addStyle(STYLE_STRING, s, i)
                    } else if (ch.isLetter()) {
                        val s = i
                        while (i < len && (text[i].isLetterOrDigit() || text[i] == '-' || text[i] == ':')) i++
                        addStyle(STYLE_PROPERTY, s, i)
                    } else {
                        i++
                    }
                }
                if (i < len && text[i] == '>') {
                    addStyle(STYLE_TYPE, i, i + 1)
                    i++
                }
                continue
            }
            i++
        }
    }

    private val inlineCode = SpanStyle(color = palette.inlineCode)
    private val emphasis = SpanStyle(color = palette.keyword, fontStyle = FontStyle.Italic)
    private val strike = SpanStyle(color = palette.comment, textDecoration = TextDecoration.LineThrough)
    private val link = SpanStyle(color = palette.property, textDecoration = TextDecoration.Underline)
    private val pendingTask = SpanStyle(color = palette.accent)
    private val listMarker = Regex("""^(?:[-*+]|\d{1,9}[.)])\s+(\[[ xX]\](?=\s|$))?""")
    private val inlineToken = Regex(
        """\\.|`[^`]+`|\*\*[^*]+\*\*|__[^_]+__|\*[^*]+\*|(?<!\w)_[^_]+_(?!\w)|~~[^~]+~~|!?\[[^\[\]]*\]\([^()]+\)|\|"""
    )

    private fun AnnotatedString.Builder.highlightMarkdown(text: String, rainbowBrackets: Boolean) {
        if (rainbowBrackets) applyRainbowBrackets(text, CodeLanguage.Markdown)
        var fence = ""
        var codeStart = 0
        var codeLanguage = CodeLanguage.Plain
        var start = 0
        while (start < text.length) {
            val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            val line = text.substring(start, end).trimStart()
            val offset = end - line.length
            if (fence.isNotEmpty()) {
                if (line.startsWith(fence) && line.drop(fence.length).trimEnd().all { it == fence[0] }) {
                    highlightFence(text, codeStart, start, codeLanguage, rainbowBrackets)
                    addStyle(STYLE_COMMENT, offset, end)
                    fence = ""
                }
            } else if (line.startsWith("```") || line.startsWith("~~~")) {
                fence = line.takeWhile { it == line[0] }
                val hint = line.drop(fence.length).trim().takeWhile { !it.isWhitespace() }
                codeLanguage = when (hint.lowercase(Locale.ROOT)) {
                    "kotlin" -> CodeLanguage.Kotlin
                    "python" -> CodeLanguage.Python
                    "javascript", "typescript" -> CodeLanguage.JavaScript
                    "shell" -> CodeLanguage.Shell
                    else -> CodeLanguageDetector.detect("a.$hint")
                }
                codeStart = end + 1
                addStyle(STYLE_COMMENT, offset, end)
                if (hint.isNotEmpty()) addStyle(STYLE_TYPE, offset + fence.length, end)
            } else if (line.isNotEmpty()) {
                highlightMarkdownLine(line, offset)
            }
            start = end + 1
        }
        if (fence.isNotEmpty()) highlightFence(text, codeStart, text.length, codeLanguage, rainbowBrackets)
    }

    private fun AnnotatedString.Builder.highlightFence(
        text: String, start: Int, end: Int, language: CodeLanguage, rainbowBrackets: Boolean,
    ) {
        if (start >= end) return
        if (language == CodeLanguage.Plain || language == CodeLanguage.Markdown) {
            addStyle(STYLE_STRING, start, end)
            return
        }
        val block = highlightBase(text.substring(start, end), language, rainbowBrackets)
        for (span in block.spanStyles) addStyle(span.item, start + span.start, start + span.end)
    }

    private fun AnnotatedString.Builder.highlightMarkdownLine(line: String, offset: Int) {
        val level = line.takeWhile { it == '#' }.length
        if (level in 1..6 && (level == line.length || line[level].isWhitespace())) {
            addStyle(headings[level - 1], offset, offset + line.length)
        } else if (line.startsWith('>')) {
            addStyle(quote, offset, offset + line.length)
        }
        val marker = listMarker.find(line)
        if (marker != null) {
            addStyle(STYLE_NUMBER, offset, offset + marker.value.takeWhile { !it.isWhitespace() }.length)
            marker.groups[1]?.let { task ->
                val style = if (task.value[1] == ' ') pendingTask else STYLE_STRING
                addStyle(style, offset + task.range.first, offset + task.range.last + 1)
            }
        }
        for (token in inlineToken.findAll(line, marker?.value?.length ?: 0)) {
            val start = offset + token.range.first
            val end = offset + token.range.last + 1
            val value = token.value
            when (value[0]) {
                '`' -> addStyle(inlineCode, start, end)
                '*', '_' -> addStyle(if (value[1] == value[0]) strong else emphasis, start, end)
                '~' -> addStyle(strike, start, end)
                '|' -> addStyle(STYLE_TYPE, start, end)
                '[', '!' -> {
                    val url = start + value.indexOf("](") + 2
                    addStyle(STYLE_KEYWORD, start, end)
                    addStyle(link, url, end - 1)
                }
            }
        }
    }
}

class SyntaxHighlightBaseCache {
    private var lastText: String? = null
    private var lastLanguage: CodeLanguage? = null
    private var lastRainbow: Boolean = false
    private var lastAnnotated: AnnotatedString? = null

    fun getOrCompute(
        text: String,
        language: CodeLanguage,
        rainbowBrackets: Boolean,
    ): AnnotatedString {
        val cached = lastAnnotated
        if (cached != null && lastText == text && lastLanguage == language && lastRainbow == rainbowBrackets) {
            return cached
        }
        return editorHighlighter.highlightBase(
            text = text,
            language = language,
            rainbowBrackets = rainbowBrackets,
        ).also {
            lastText = text
            lastLanguage = language
            lastRainbow = rainbowBrackets
            lastAnnotated = it
        }
    }
}

class CachedSyntaxVisualTransformation(
    private val baseCache: SyntaxHighlightBaseCache,
    private val language: CodeLanguage,
    private val rainbowBrackets: Boolean,
    private val searchMatches: List<IntRange>,
    private val activeMatchIndex: Int,
    private val selectionMatches: List<IntRange>,
) : VisualTransformation {
    private var lastFinalText: String? = null
    private var lastFinalResult: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val cachedFinal = lastFinalResult
        if (cachedFinal != null && lastFinalText == raw) {
            return cachedFinal
        }
        val base = baseCache.getOrCompute(
            text = raw,
            language = language,
            rainbowBrackets = rainbowBrackets,
        )
        val decorated = editorHighlighter.overlayDecorations(
            base = base,
            searchMatches = searchMatches,
            activeMatchIndex = activeMatchIndex,
            selectionMatches = selectionMatches,
        )
        val transformed = TransformedText(decorated, OffsetMapping.Identity)
        lastFinalText = raw
        lastFinalResult = transformed
        return transformed
    }
}

object EditorSmartInput {
    private val AUTO_CLOSE_PAIRS = mapOf(
        '(' to ')',
        '[' to ']',
        '{' to '}',
        '"' to '"',
        '\'' to '\'',
        '`' to '`',
    )

    private val HTML_VOID_TAGS = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr",
    )

    fun processTextChange(
        previous: TextFieldValue,
        incoming: TextFieldValue,
        language: CodeLanguage = CodeLanguage.Plain,
        indentUnit: String = "  ",
        autoIndent: Boolean,
        autoCloseBrackets: Boolean,
        autoCloseTags: Boolean = true,
    ): TextFieldValue {
        if (previous.text == incoming.text) return incoming
        if (!incoming.selection.collapsed) return incoming

        if (autoCloseTags && language == CodeLanguage.Html) {
            tryPairedTagAutoRename(previous, incoming)?.let { return it }
        }

        val delta = incoming.text.length - previous.text.length
        if (delta != 1) return incoming

        val cursor = incoming.selection.start
        if (cursor <= 0 || cursor > incoming.text.length) return incoming
        val insertedChar = incoming.text[cursor - 1]

        if (autoIndent && insertedChar == '\n') {
            val prevLineStart = incoming.text.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
            val prevLine = incoming.text.substring(prevLineStart, cursor - 1)
            val baseIndent = prevLine.takeWhile { it == ' ' || it == '\t' }
            val trimmedPrev = prevLine.trimEnd()
            val extraIndent = if (trimmedPrev.endsWith("{") ||
                trimmedPrev.endsWith(":") ||
                trimmedPrev.endsWith("(") ||
                trimmedPrev.endsWith("[")
            ) {
                indentUnit
            } else {
                ""
            }
            val insertIndent = baseIndent + extraIndent
            if (insertIndent.isNotEmpty()) {
                val updated = incoming.text.substring(0, cursor) + insertIndent + incoming.text.substring(cursor)
                val nextCursor = cursor + insertIndent.length
                return incoming.copy(text = updated, selection = TextRange(nextCursor))
            }
            return incoming
        }

        if (autoCloseTags && language == CodeLanguage.Html && insertedChar == '>') {
            val tagStart = incoming.text.lastIndexOf('<', cursor - 2)
            val prevClose = incoming.text.lastIndexOf('>', cursor - 2)
            if (tagStart >= 0 && tagStart > prevClose) {
                val inside = incoming.text.substring(tagStart + 1, cursor - 1)
                if (inside.isNotEmpty() && !inside.startsWith("/") && !inside.startsWith("!") &&
                    !inside.startsWith("?") && !inside.trimEnd().endsWith("/")
                ) {
                    val tagName = inside.takeWhile { it.isLetterOrDigit() || it == '-' || it == ':' }
                    if (tagName.isNotEmpty() && tagName.lowercase(Locale.ROOT) !in HTML_VOID_TAGS) {
                        val closingTag = "</$tagName>"
                        if (!incoming.text.startsWith(closingTag, cursor)) {
                            val updated = incoming.text.substring(0, cursor) + closingTag + incoming.text.substring(cursor)
                            return incoming.copy(text = updated, selection = TextRange(cursor))
                        }
                    }
                }
            }
        }

        if (autoCloseBrackets) {
            val closing = AUTO_CLOSE_PAIRS[insertedChar]
            if (closing != null) {
                val nextChar = incoming.text.getOrNull(cursor)
                if (insertedChar == closing && nextChar == closing) {
                    val skipped = incoming.text.removeRange(cursor - 1, cursor)
                    return incoming.copy(text = skipped, selection = TextRange(cursor))
                }
                if (nextChar == null || nextChar.isWhitespace() || nextChar in ")]},;:") {
                    val updated = incoming.text.substring(0, cursor) + closing + incoming.text.substring(cursor)
                    return incoming.copy(text = updated, selection = TextRange(cursor))
                }
            }
        }

        return incoming
    }

    private fun tryPairedTagAutoRename(
        previous: TextFieldValue,
        incoming: TextFieldValue,
    ): TextFieldValue? {
        val oldText = previous.text
        val newText = incoming.text
        val delta = newText.length - oldText.length
        if (delta == 0 || kotlin.math.abs(delta) > 1) return null
        val cursor = incoming.selection.start
        if (cursor < 0 || cursor > newText.length) return null

        val editPosOld = if (delta > 0) (cursor - 1).coerceIn(0, oldText.length) else cursor.coerceIn(0, oldText.length)
        val ltOld = oldText.lastIndexOf('<', (editPosOld - 1).coerceAtLeast(0))
        val gtOldBefore = oldText.lastIndexOf('>', (editPosOld - 1).coerceAtLeast(0))
        if (ltOld < 0 || ltOld < gtOldBefore) return null
        val gtOld = oldText.indexOf('>', ltOld + 1)
        if (gtOld < 0 || editPosOld > gtOld) return null

        val isCloseTag = ltOld + 1 < oldText.length && oldText[ltOld + 1] == '/'
        val nameStartOld = if (isCloseTag) ltOld + 2 else ltOld + 1
        var nameEndOld = nameStartOld
        while (nameEndOld < gtOld && isTagNameChar(oldText[nameEndOld])) nameEndOld++
        if (editPosOld !in nameStartOld..nameEndOld) return null
        val oldTagName = oldText.substring(nameStartOld, nameEndOld)
        if (oldTagName.isEmpty() || oldTagName.lowercase(Locale.ROOT) in HTML_VOID_TAGS) return null
        if (!isCloseTag && oldText.substring(ltOld, gtOld).trimEnd().endsWith("/")) return null

        val nameStartNew = nameStartOld
        val nameEndNew = (nameEndOld + delta).coerceIn(nameStartNew, newText.length)
        val newTagName = newText.substring(nameStartNew, nameEndNew)
        if (newTagName.isEmpty() || !newTagName.all(::isTagNameChar)) return null
        if (newTagName == oldTagName) return null

        val pairedRange = if (!isCloseTag) {
            findMatchingCloseTagName(newText, gtOld + delta + 1, oldTagName)
        } else {
            findMatchingOpenTagName(newText, ltOld, oldTagName)
        } ?: return null

        val updated = newText.substring(0, pairedRange.first) + newTagName + newText.substring(pairedRange.last + 1)
        val nextCursor = if (pairedRange.first < cursor) {
            (cursor + (newTagName.length - oldTagName.length)).coerceIn(0, updated.length)
        } else {
            cursor
        }
        return incoming.copy(text = updated, selection = TextRange(nextCursor))
    }

    private fun isTagNameChar(c: Char): Boolean = c.isLetterOrDigit() || c == '-' || c == ':' || c == '_'

    private fun findMatchingCloseTagName(text: String, searchFrom: Int, tagName: String): IntRange? {
        var depth = 1
        var i = searchFrom.coerceAtLeast(0)
        val limit = (searchFrom + 16_000).coerceAtMost(text.length)
        while (i < limit) {
            val lt = text.indexOf('<', i)
            if (lt < 0 || lt >= limit) return null
            val gt = text.indexOf('>', lt + 1)
            if (gt < 0 || gt >= limit) return null
            val closing = lt + 1 < gt && text[lt + 1] == '/'
            val ns = if (closing) lt + 2 else lt + 1
            var ne = ns
            while (ne < gt && isTagNameChar(text[ne])) ne++
            val name = text.substring(ns, ne)
            val selfClosing = !closing && text.substring(lt, gt).trimEnd().endsWith("/")
            if (name == tagName && !selfClosing) {
                if (closing) {
                    depth--
                    if (depth == 0) return ns until ne
                } else {
                    depth++
                }
            }
            i = gt + 1
        }
        return null
    }

    private fun findMatchingOpenTagName(text: String, searchEnd: Int, tagName: String): IntRange? {
        var depth = 1
        var i = searchEnd.coerceAtMost(text.length)
        val limit = (searchEnd - 16_000).coerceAtLeast(0)
        while (i > limit) {
            val lt = text.lastIndexOf('<', i - 1)
            if (lt < limit) return null
            val gt = text.indexOf('>', lt + 1)
            if (gt < 0 || gt >= searchEnd) {
                i = lt
                continue
            }
            val closing = lt + 1 < gt && text[lt + 1] == '/'
            val ns = if (closing) lt + 2 else lt + 1
            var ne = ns
            while (ne < gt && isTagNameChar(text[ne])) ne++
            val name = text.substring(ns, ne)
            val selfClosing = !closing && text.substring(lt, gt).trimEnd().endsWith("/")
            if (name == tagName && !selfClosing) {
                if (closing) {
                    depth++
                } else {
                    depth--
                    if (depth == 0) return ns until ne
                }
            }
            i = lt
        }
        return null
    }

    fun computeLocalCompletions(
        value: TextFieldValue,
        language: CodeLanguage,
        maxSuggestions: Int = 6,
    ): Pair<String, List<String>> {
        if (!value.selection.collapsed) return "" to emptyList()
        val cursor = value.selection.start
        val text = value.text
        if (cursor <= 1 || cursor > text.length) return "" to emptyList()

        var wordStart = cursor
        while (wordStart > 0 && (text[wordStart - 1].isLetterOrDigit() || text[wordStart - 1] == '_')) {
            wordStart--
        }
        val prefix = text.substring(wordStart, cursor)
        if (prefix.length < 2 || !prefix.first().let { it.isLetter() || it == '_' }) {
            return "" to emptyList()
        }

        val candidates = LinkedHashSet<String>()

        for (kw in keywordsForLanguage(language)) {
            if (kw.length > prefix.length && kw.startsWith(prefix, ignoreCase = true)) {
                candidates += kw
            }
        }

        val scanLimit = text.length.coerceAtMost(24_000)
        val prefixLen = prefix.length
        var i = 0
        while (i < scanLimit) {
            val ch = text[i]
            if (ch.isLetter() || ch == '_') {
                val s = i
                i++
                while (i < scanLimit && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                if (s != wordStart && i - s > prefixLen &&
                    text.regionMatches(s, prefix, 0, prefixLen, ignoreCase = true)
                ) {
                    candidates += text.substring(s, i)
                    if (candidates.size >= 32) break
                }
            } else {
                i++
            }
        }

        val sorted = candidates
            .sortedWith(compareBy<String>({ !it.startsWith(prefix) }, { it.length }, { it }))
            .take(maxSuggestions)
        return prefix to sorted
    }
}

class EditorUndoManager(initialValue: TextFieldValue) {
    private data class UndoPatch(
        val offset: Int,
        val removed: String,
        val inserted: String,
        val beforeSelection: TextRange,
        val afterSelection: TextRange,
    ) {
        val charCost: Int get() = removed.length + inserted.length
    }

    private val undoStack = ArrayDeque<UndoPatch>()
    private val redoStack = ArrayDeque<UndoPatch>()
    private var currentSnapshot: TextFieldValue = initialValue
    private var lastPushTimeMs: Long = 0L
    private var totalPatchChars: Int = 0

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    private fun computePatch(before: TextFieldValue, after: TextFieldValue): UndoPatch {
        val oldText = before.text
        val newText = after.text
        val oldLen = oldText.length
        val newLen = newText.length
        val minLen = if (oldLen < newLen) oldLen else newLen

        val beforeMin = before.selection.min.coerceIn(0, oldLen)
        val beforeMax = before.selection.max.coerceIn(beforeMin, oldLen)
        val afterPos = after.selection.start.coerceIn(0, newLen)
        val delta = newLen - oldLen
        if (delta >= 0) {
            val candPrefix = beforeMin.coerceAtMost(afterPos)
            val candOldEnd = beforeMax
            val candNewEnd = candOldEnd + delta
            if (candNewEnd in candPrefix..newLen &&
                oldText.regionMatches(0, newText, 0, candPrefix) &&
                oldText.regionMatches(candOldEnd, newText, candNewEnd, oldLen - candOldEnd)
            ) {
                return UndoPatch(
                    offset = candPrefix,
                    removed = if (candOldEnd > candPrefix) oldText.substring(candPrefix, candOldEnd) else "",
                    inserted = if (candNewEnd > candPrefix) newText.substring(candPrefix, candNewEnd) else "",
                    beforeSelection = before.selection,
                    afterSelection = after.selection,
                )
            }
        } else {
            val candPrefix = afterPos.coerceAtMost(oldLen)
            val candOldEnd = (candPrefix - delta).coerceAtMost(oldLen)
            if (oldText.regionMatches(0, newText, 0, candPrefix) &&
                oldText.regionMatches(candOldEnd, newText, candPrefix, oldLen - candOldEnd)
            ) {
                return UndoPatch(
                    offset = candPrefix,
                    removed = oldText.substring(candPrefix, candOldEnd),
                    inserted = "",
                    beforeSelection = before.selection,
                    afterSelection = after.selection,
                )
            }
        }

        var lo = 0
        var hi = minLen
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (oldText.regionMatches(lo, newText, lo, mid - lo)) lo = mid else hi = mid - 1
        }
        val prefix = lo
        val maxSuffix = minLen - prefix
        var sLo = 0
        var sHi = maxSuffix
        while (sLo < sHi) {
            val mid = (sLo + sHi + 1) ushr 1
            val len = mid - sLo
            if (oldText.regionMatches(oldLen - mid, newText, newLen - mid, len)) sLo = mid else sHi = mid - 1
        }
        val oldEnd = oldLen - sLo
        val newEnd = newLen - sLo
        return UndoPatch(
            offset = prefix,
            removed = oldText.substring(prefix, oldEnd),
            inserted = newText.substring(prefix, newEnd),
            beforeSelection = before.selection,
            afterSelection = after.selection,
        )
    }

    private fun trimBudget() {
        while (undoStack.size > MAX_UNDO_STEPS || (undoStack.size > 1 && totalPatchChars > MAX_UNDO_PATCH_CHARS)) {
            val evicted = undoStack.removeFirst()
            totalPatchChars -= evicted.charCost
        }
    }

    fun recordChange(next: TextFieldValue, nowMs: Long = System.currentTimeMillis()) {
        if (next.text == currentSnapshot.text) {
            currentSnapshot = next
            return
        }
        val delta = kotlin.math.abs(next.text.length - currentSnapshot.text.length)
        val patch = computePatch(currentSnapshot, next)
        val isBoundary = delta > 1 || next.text.endsWith("\n") || (nowMs - lastPushTimeMs > 420L)
        if (!isBoundary && undoStack.isNotEmpty()) {
            val prev = undoStack.last()

            if (patch.removed.isEmpty() && prev.removed.isEmpty() &&
                patch.offset == prev.offset + prev.inserted.length
            ) {
                val merged = prev.copy(
                    inserted = prev.inserted + patch.inserted,
                    afterSelection = patch.afterSelection,
                )
                totalPatchChars += patch.inserted.length
                undoStack[undoStack.lastIndex] = merged
            } else {
                undoStack.addLast(patch)
                totalPatchChars += patch.charCost
            }
        } else {
            undoStack.addLast(patch)
            totalPatchChars += patch.charCost
        }
        trimBudget()
        redoStack.clear()
        currentSnapshot = next
        lastPushTimeMs = nowMs
    }

    fun undo(): TextFieldValue? {
        if (undoStack.isEmpty()) return null
        val patch = undoStack.removeLast()
        totalPatchChars -= patch.charCost
        val text = currentSnapshot.text
        val restoredText = buildString(text.length - patch.inserted.length + patch.removed.length) {
            append(text, 0, patch.offset)
            append(patch.removed)
            append(text, patch.offset + patch.inserted.length, text.length)
        }
        redoStack.addLast(patch)
        currentSnapshot = TextFieldValue(text = restoredText, selection = patch.beforeSelection)
        lastPushTimeMs = 0L
        return currentSnapshot
    }

    fun redo(): TextFieldValue? {
        if (redoStack.isEmpty()) return null
        val patch = redoStack.removeLast()
        val text = currentSnapshot.text
        val restoredText = buildString(text.length - patch.removed.length + patch.inserted.length) {
            append(text, 0, patch.offset)
            append(patch.inserted)
            append(text, patch.offset + patch.removed.length, text.length)
        }
        undoStack.addLast(patch)
        totalPatchChars += patch.charCost
        trimBudget()
        currentSnapshot = TextFieldValue(text = restoredText, selection = patch.afterSelection)
        lastPushTimeMs = 0L
        return currentSnapshot
    }

    private companion object {
        const val MAX_UNDO_STEPS = 120
        const val MAX_UNDO_PATCH_CHARS = 4 * 1024 * 1024
    }
}

object EditorFoldEngine {
    const val FOLD_MARKER = "  ⋯"

    fun computeFoldableEndLines(text: String, tabSize: Int = 2): Map<Int, Int> {
        val len = text.length
        if (len == 0 || len > 120_000) return emptyMap()
        val safeTab = tabSize.coerceIn(1, 8)
        val markerLen = FOLD_MARKER.length
        val result = HashMap<Int, Int>(64)
        var openHeaders = IntArray(64)
        var openIndents = IntArray(64)
        var depth = 0
        var lastContentLine = -1
        var lineIdx = 0
        var lineStart = 0

        while (lineStart <= len) {
            val nl = text.indexOf('\n', lineStart)
            val lineEnd = if (nl < 0) len else nl

            var cols = 0
            var pos = lineStart
            while (pos < lineEnd) {
                when (text[pos]) {
                    ' ' -> cols += 1
                    '\t' -> cols += safeTab - (cols % safeTab)
                    else -> break
                }
                pos++
            }

            var isBlank = true
            var checkPos = pos
            while (checkPos < lineEnd) {
                if (!text[checkPos].isWhitespace()) {
                    isBlank = false
                    break
                }
                checkPos++
            }
            if (!isBlank) {
                while (depth > 0 && openIndents[depth - 1] >= cols) {
                    val header = openHeaders[--depth]
                    if (lastContentLine > header) result[header] = lastContentLine
                }
                val hasMarker = lineEnd - lineStart >= markerLen &&
                    text.regionMatches(lineEnd - markerLen, FOLD_MARKER, 0, markerLen)
                if (!hasMarker) {
                    if (depth == openHeaders.size) {
                        openHeaders = openHeaders.copyOf(depth * 2)
                        openIndents = openIndents.copyOf(depth * 2)
                    }
                    openHeaders[depth] = lineIdx
                    openIndents[depth] = cols
                    depth++
                }
                lastContentLine = lineIdx
            }

            if (nl < 0) break
            lineStart = nl + 1
            lineIdx++
        }

        while (depth > 0) {
            val header = openHeaders[--depth]
            if (lastContentLine > header) result[header] = lastContentLine
        }
        return result
    }

    fun foldAt(
        displayedText: String,
        foldedBlocks: Map<Int, List<String>>,
        headerLineIdx: Int,
        tabSize: Int = 2,
    ): Pair<String, Map<Int, List<String>>>? {
        if (headerLineIdx in foldedBlocks) {
            return unfoldAt(displayedText, foldedBlocks, headerLineIdx)
        }
        val foldEnd = computeFoldableEndLines(displayedText, tabSize)[headerLineIdx] ?: return null
        val lines = displayedText.split('\n')
        if (headerLineIdx !in lines.indices || foldEnd !in (headerLineIdx + 1) until lines.size) return null

        val expandedHidden = ArrayList<String>((foldEnd - headerLineIdx) * 2)
        for (k in (headerLineIdx + 1)..foldEnd) {
            val nested = foldedBlocks[k]
            if (nested != null) {
                expandedHidden.add(lines[k].removeSuffix(FOLD_MARKER))
                expandedHidden.addAll(nested)
            } else {
                expandedHidden.add(lines[k])
            }
        }

        val removedCount = foldEnd - headerLineIdx
        val nextLines = ArrayList<String>(lines.size - removedCount)
        for (k in 0 until headerLineIdx) nextLines.add(lines[k])
        nextLines.add(lines[headerLineIdx] + FOLD_MARKER)
        for (k in (foldEnd + 1) until lines.size) nextLines.add(lines[k])

        val nextFolds = LinkedHashMap<Int, List<String>>()
        for ((key, value) in foldedBlocks) {
            when {
                key < headerLineIdx -> nextFolds[key] = value
                key > foldEnd -> nextFolds[key - removedCount] = value
            }
        }
        nextFolds[headerLineIdx] = expandedHidden
        return nextLines.joinToString("\n") to nextFolds
    }

    fun unfoldAt(
        displayedText: String,
        foldedBlocks: Map<Int, List<String>>,
        headerLineIdx: Int,
    ): Pair<String, Map<Int, List<String>>>? {
        val hidden = foldedBlocks[headerLineIdx] ?: return null
        val lines = displayedText.split('\n')
        if (headerLineIdx !in lines.indices) return null

        val nextLines = ArrayList<String>(lines.size + hidden.size)
        for (k in 0 until headerLineIdx) nextLines.add(lines[k])
        nextLines.add(lines[headerLineIdx].removeSuffix(FOLD_MARKER))
        nextLines.addAll(hidden)
        for (k in (headerLineIdx + 1) until lines.size) nextLines.add(lines[k])

        val nextFolds = LinkedHashMap<Int, List<String>>()
        for ((key, value) in foldedBlocks) {
            when {
                key < headerLineIdx -> nextFolds[key] = value
                key > headerLineIdx -> nextFolds[key + hidden.size] = value
            }
        }
        return nextLines.joinToString("\n") to nextFolds
    }

    fun expandAll(displayedText: String, foldedBlocks: Map<Int, List<String>>): String {
        if (foldedBlocks.isEmpty()) return displayedText
        val lines = displayedText.split('\n')
        val out = ArrayList<String>(lines.size + foldedBlocks.values.sumOf { it.size })
        for (i in lines.indices) {
            val hidden = foldedBlocks[i]
            if (hidden != null) {
                out.add(lines[i].removeSuffix(FOLD_MARKER))
                out.addAll(hidden)
            } else {
                out.add(lines[i])
            }
        }
        return out.joinToString("\n")
    }

    fun computeRealLineNumbers(displayedLineCount: Int, foldedBlocks: Map<Int, List<String>>): IntArray {
        val result = IntArray(displayedLineCount.coerceAtLeast(1))
        var realLine = 1
        for (i in 0 until result.size) {
            result[i] = realLine
            realLine += 1 + (foldedBlocks[i]?.size ?: 0)
        }
        return result
    }
}

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class CodeBlock(val language: CodeLanguage, val languageLabel: String, val code: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class TaskItem(val checked: Boolean, val text: String) : MarkdownBlock
    data class BulletItem(val bullet: String, val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

fun parseMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val lines = raw.lines()
    val blocks = mutableListOf<MarkdownBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> i++
            trimmed.startsWith("```") -> {
                val langHint = trimmed.removePrefix("```").trim()
                val lang = if (langHint.isEmpty()) CodeLanguage.Plain else CodeLanguageDetector.detect("a.$langHint")
                i++
                val codeLines = mutableListOf<String>()
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines += lines[i]
                    i++
                }
                if (i < lines.size) i++
                blocks += MarkdownBlock.CodeBlock(
                    language = lang,
                    languageLabel = langHint.ifEmpty { "code" },
                    code = codeLines.joinToString("\n"),
                )
            }
            trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                blocks += MarkdownBlock.Divider
                i++
            }
            trimmed.startsWith("#") -> {
                val level = trimmed.takeWhile { it == '#' }.length.coerceIn(1, 6)
                val title = trimmed.drop(level).trimStart()
                blocks += MarkdownBlock.Heading(level, title)
                i++
            }
            trimmed.startsWith(">") -> {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines += lines[i].trim().removePrefix(">").trimStart()
                    i++
                }
                blocks += MarkdownBlock.Quote(quoteLines.joinToString("\n"))
            }
            trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ") -> {
                blocks += MarkdownBlock.TaskItem(true, trimmed.drop(6))
                i++
            }
            trimmed.startsWith("- [ ] ") -> {
                blocks += MarkdownBlock.TaskItem(false, trimmed.drop(6))
                i++
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                blocks += MarkdownBlock.BulletItem("•", trimmed.drop(2))
                i++
            }
            trimmed.firstOrNull()?.isDigit() == true && trimmed.indexOf(". ") in 1..3 -> {
                val idx = trimmed.indexOf(". ")
                blocks += MarkdownBlock.BulletItem(trimmed.substring(0, idx + 1), trimmed.substring(idx + 2))
                i++
            }
            else -> {
                val paraLines = mutableListOf<String>()
                while (i < lines.size) {
                    val cur = lines[i].trim()
                    if (cur.isEmpty() ||
                        cur.startsWith("#") ||
                        cur.startsWith("```") ||
                        cur.startsWith(">") ||
                        cur.startsWith("- ") ||
                        cur.startsWith("* ") ||
                        cur == "---"
                    ) {
                        break
                    }
                    paraLines += cur
                    i++
                }
                blocks += MarkdownBlock.Paragraph(paraLines.joinToString("\n"))
            }
        }
    }
    return blocks
}

fun buildMarkdownInlineText(raw: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = raw.length
    while (i < len) {
        when {
            raw[i] == '`' -> {
                val close = raw.indexOf('`', i + 1)
                if (close > i + 1) {
                    pushStyle(
                        SpanStyle(
                            color = previewHighlighter.palette.number,
                            background = EditorColors.SurfaceContainer,
                        ),
                    )
                    append(" ${raw.substring(i + 1, close)} ")
                    pop()
                    i = close + 1
                } else {
                    append(raw[i++])
                }
            }
            i + 1 < len && raw[i] == '*' && raw[i + 1] == '*' -> {
                val close = raw.indexOf("**", i + 2)
                if (close > i + 2) {
                    pushStyle(
                        SpanStyle(
                            color = EditorColors.AccentBlue,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    append(raw.substring(i + 2, close))
                    pop()
                    i = close + 2
                } else {
                    append(raw[i++])
                }
            }
            raw[i] == '*' -> {
                val close = raw.indexOf('*', i + 1)
                if (close > i + 1) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(raw.substring(i + 1, close))
                    pop()
                    i = close + 1
                } else {
                    append(raw[i++])
                }
            }
            raw[i] == '[' -> {
                val closeBracket = raw.indexOf(']', i + 1)
                val closeParen = if (closeBracket > i && closeBracket + 1 < len && raw[closeBracket + 1] == '(') {
                    raw.indexOf(')', closeBracket + 2)
                } else {
                    -1
                }
                if (closeParen > closeBracket + 2) {
                    pushStyle(SpanStyle(color = EditorColors.AccentBlue))
                    append(raw.substring(i + 1, closeBracket))
                    pop()
                    i = closeParen + 1
                } else {
                    append(raw[i++])
                }
            }
            else -> append(raw[i++])
        }
    }
}
