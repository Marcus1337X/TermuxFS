package com.termux.x.ui.editor

import android.annotation.SuppressLint
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface as AndroidTypeface
import android.view.KeyEvent
import android.view.inputmethod.InputConnectionWrapper
import android.view.ViewGroup.LayoutParams
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.termux.x.ui.components.PressHighlight
import com.termux.x.ui.components.AdaptiveBottomSheet
import com.termux.x.ui.components.EditorGearIcon
import com.termux.x.ui.components.FileActionToastPill
import com.termux.x.ui.components.SheetDualActionButtons
import com.termux.x.ui.components.SheetSingleActionButton
import com.termux.x.ui.components.SheetTitleHeader
import com.termux.x.ui.components.WorkspaceDialogActions
import com.termux.x.ui.model.EditorPreferences
import com.termux.x.ui.theme.AppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.ByteArrayInputStream
import kotlin.math.max
import kotlin.math.roundToInt

internal data class EditorPosition(val offset: Int, val screenY: Float, val horizontal: Int, val cursor: Int)

private data class ScrollAnchor(val offset: Int, val screenY: Float, val scrollAtCapture: Int? = null)

private data class PreviewOrigin(val selection: TextRange, val x: Int, val y: Int)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun EditorInput(
    colors: TextSelectionColors,
    onCut: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val cut by rememberUpdatedState(onCut)
    val interceptor = remember {
        PlatformTextInputInterceptor { request, next ->
            next.startInputMethod { info ->
                object : InputConnectionWrapper(request.createInputConnection(info), false) {
                    override fun performContextMenuAction(id: Int): Boolean {
                        if (id != android.R.id.cut) return super.performContextMenuAction(id)
                        cut()
                        return true
                    }
                }
            }
        }
    }
    InterceptPlatformTextInput(interceptor) {
        CompositionLocalProvider(LocalTextSelectionColors provides colors) {
            content(Modifier.onPreviewKeyEvent {
                val event = it.nativeKeyEvent
                val isCut = event.keyCode == KeyEvent.KEYCODE_CUT ||
                    (event.keyCode == KeyEvent.KEYCODE_X && event.hasModifiers(KeyEvent.META_CTRL_ON))
                if (isCut && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) cut()
                isCut
            })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CodeEditorOverlay(
    documentId: String,
    storage: com.termux.x.Storage,
    documentPath: List<String>,
    fileName: String,
    initialContent: String,
    editorPrefs: EditorPreferences,
    onRequestShowImeWindowMode: () -> Unit,
    onLockImeHidden: () -> Unit,
    onSave: suspend (String) -> Unit,
    onClose: () -> Unit,
    initialPosition: EditorPosition?,
    onPause: (EditorPosition) -> Unit,
) = MaterialTheme(colorScheme = EditorColors.Scheme) {
    val language = remember(fileName) { CodeLanguageDetector.detect(fileName) }
    val previewKind = remember(fileName) { CodeLanguageDetector.previewKind(fileName) }

    var fieldValue by remember(documentId) {
        val cursor = (initialPosition?.cursor ?: 0).coerceIn(0, initialContent.length)
        mutableStateOf(TextFieldValue(text = initialContent, selection = TextRange(cursor)))
    }
    var followEndFor by remember(documentId) { mutableStateOf<TextRange?>(null) }
    val activeOffset = if (fieldValue.selection == followEndFor) fieldValue.selection.end else fieldValue.selection.start
    var foldedBlocks by remember(documentId) {
        mutableStateOf<Map<Int, List<String>>>(emptyMap())
    }
    val undoManager = remember(documentId) { EditorUndoManager(fieldValue) }
    var docVersion by remember(documentId) { mutableIntStateOf(0) }
    var savedVersion by remember(documentId) { mutableIntStateOf(0) }
    var undoAvailable by remember(documentId) { mutableStateOf(false) }
    var redoAvailable by remember(documentId) { mutableStateOf(false) }
    var editorFocused by remember(documentId) { mutableStateOf(false) }
    var textLayoutResult by remember(documentId) { mutableStateOf<TextLayoutResult?>(null) }

    val isDirty = docVersion != savedVersion

    var showSearchBar by remember(documentId) { mutableStateOf(false) }
    var searchQuery by remember(documentId) { mutableStateOf("") }
    var replaceQuery by remember(documentId) { mutableStateOf("") }
    var searchOptions by remember(documentId) { mutableStateOf(EditorSearchOptions()) }
    var showSearchOptions by remember(documentId) { mutableStateOf(false) }
    var activeMatchIndex by remember(documentId) { mutableIntStateOf(0) }

    var previewOrigin by remember(documentId) { mutableStateOf<PreviewOrigin?>(null) }
    var showUnsavedConfirm by remember(documentId) { mutableStateOf(false) }
    var localToast by remember(documentId) { mutableStateOf<String?>(null) }
    var localToastVersion by remember(documentId) { mutableIntStateOf(0) }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState(initial = initialPosition?.horizontal ?: 0)
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val editorFocusRequester = remember { FocusRequester() }
    val searchFocusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val syntaxBaseCache = remember(documentId) { SyntaxHighlightBaseCache() }

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
    }

    LaunchedEffect(localToastVersion) {
        if (localToastVersion > 0 && localToast != null) {
            delay(1500L)
            localToast = null
        }
    }

    fun showToast(message: String) {
        localToast = message
        localToastVersion++
    }

    fun canonicalFullText(): String = EditorFoldEngine.expandAll(fieldValue.text, foldedBlocks)

    fun expandAllFoldsKeepingCursor() {
        if (foldedBlocks.isEmpty()) return
        val expanded = EditorFoldEngine.expandAll(fieldValue.text, foldedBlocks)
        val clampedCursor = fieldValue.selection.start.coerceIn(0, expanded.length)
        foldedBlocks = emptyMap()
        fieldValue = fieldValue.copy(text = expanded, selection = TextRange(clampedCursor))
    }

    LaunchedEffect(editorPrefs.codeFolding) {
        if (!editorPrefs.codeFolding && foldedBlocks.isNotEmpty()) {
            expandAllFoldsKeepingCursor()
        }
    }

    val searchMatches by remember(showSearchBar, searchQuery, searchOptions, fieldValue.text) {
        derivedStateOf {
            if (!showSearchBar || searchQuery.isEmpty()) {
                emptyList()
            } else {
                editorHighlighter.findMatches(fieldValue.text, searchQuery, searchOptions)
            }
        }
    }
    val safeActiveMatchIndex = if (searchMatches.isEmpty()) {
        -1
    } else {
        activeMatchIndex.coerceIn(0, searchMatches.lastIndex)
    }

    val selectionMatches by remember(fieldValue.text, fieldValue.selection) {
        derivedStateOf {
            editorHighlighter.findSelectionMatches(fieldValue.text, fieldValue.selection)
        }
    }

    val logicalLineStarts = remember(fieldValue.text) {
        val txt = fieldValue.text
        var starts = IntArray(16)
        var count = 1
        var newline = txt.indexOf('\n')
        while (newline >= 0) {
            if (count == starts.size) starts = starts.copyOf(count * 2)
            starts[count++] = newline + 1
            newline = txt.indexOf('\n', newline + 1)
        }
        starts.copyOf(count)
    }

    val wordWrap = editorPrefs.wordWrap || remember(logicalLineStarts) {
        logicalLineStarts.indices.any { i ->
            val end = logicalLineStarts.getOrNull(i + 1) ?: fieldValue.text.length
            end - logicalLineStarts[i] > 2048
        }
    }

    var windowAnchor by remember(documentId) { mutableIntStateOf(initialPosition?.offset ?: 0) }
    var pendingScroll by remember(documentId) {
        mutableStateOf(initialPosition?.let { ScrollAnchor(it.offset.coerceIn(0, initialContent.length), it.screenY) })
    }
    var currentWindow by remember(logicalLineStarts, wordWrap) {
        mutableStateOf(EditorWindow.around(fieldValue.text, logicalLineStarts, windowAnchor, wordWrap))
    }
    val window = currentWindow
    val inputValue = window.inputValue(fieldValue)
    if (inputValue !== fieldValue) {
        LaunchedEffect(inputValue) {
            fieldValue = currentWindow.inputValue(fieldValue)
        }
    }
    fun moveWindow(offset: Int, screenY: Float) {
        windowAnchor = offset
        pendingScroll = ScrollAnchor(offset, screenY)
        currentWindow = EditorWindow.around(fieldValue.text, logicalLineStarts, offset, wordWrap)
    }
    val firstWindowLine = logicalLineStarts.logicalLineAt(window.start)
    val lastWindowLine = logicalLineStarts.logicalLineAt(window.end)
    val windowed = window.start > 0 || window.end < fieldValue.text.length
    val visualTransformation = remember(
        window,
        syntaxBaseCache,
        language,
        editorPrefs.rainbowBrackets,
        searchMatches,
        safeActiveMatchIndex,
        selectionMatches,
    ) {
        CachedSyntaxVisualTransformation(
            window = window,
            baseCache = syntaxBaseCache,
            language = language,
            rainbowBrackets = editorPrefs.rainbowBrackets,
            searchMatches = searchMatches,
            activeMatchIndex = safeActiveMatchIndex,
            selectionMatches = selectionMatches,
        )
    }

    val completionResult: Pair<String, List<String>> by remember(fieldValue, language, editorPrefs.wordCompletion) {
        derivedStateOf {
            if (!editorPrefs.wordCompletion) {
                "" to emptyList<String>()
            } else {
                EditorSmartInput.computeLocalCompletions(fieldValue, language)
            }
        }
    }

    val displayedLineCount = logicalLineStarts.size
    val realLineNumbers by remember(displayedLineCount, foldedBlocks) {
        derivedStateOf {
            if (foldedBlocks.isEmpty()) IntArray(0) else EditorFoldEngine.computeRealLineNumbers(displayedLineCount, foldedBlocks)
        }
    }
    val totalRealLineCount = remember(displayedLineCount, realLineNumbers, foldedBlocks) {
        val lastLine = realLineNumbers.lastOrNull() ?: displayedLineCount
        val lastHidden = foldedBlocks[displayedLineCount - 1]?.size ?: 0
        lastLine + lastHidden
    }

    val activeDisplayedLineIdx = logicalLineStarts.logicalLineAt(activeOffset)
    val activeRealLineNumber = realLineNumbers.getOrElse(activeDisplayedLineIdx) { activeDisplayedLineIdx + 1 }
    val activeColumnNumber = activeOffset - logicalLineStarts[activeDisplayedLineIdx] + 1

    val foldableEndLines by remember(fieldValue.text, editorPrefs.codeFolding, editorPrefs.tabSize) {
        derivedStateOf {
            if (!editorPrefs.codeFolding) {
                emptyMap()
            } else {
                EditorFoldEngine.computeFoldableEndLines(fieldValue.text, editorPrefs.tabSize)
            }
        }
    }

    fun syncUndoFlags() {
        undoAvailable = undoManager.canUndo
        redoAvailable = undoManager.canRedo
    }

    val saveLock = remember(documentId) { kotlinx.coroutines.sync.Mutex() }
    fun performSave(silent: Boolean = false, leave: Boolean = false) {
        val version = docVersion
        val text = canonicalFullText()
        coroutineScope.launch {
            saveLock.lock()
            try {
                if (version > savedVersion) {
                    onSave(text)
                    savedVersion = version
                    if (!silent) showToast("已保存")
                }
                if (leave && docVersion == version) {
                    onLockImeHidden()
                    onClose()
                }
            } catch (e: Exception) {
                showToast(e.message ?: "保存失败")
            } finally {
                saveLock.unlock()
            }
        }
    }

    val autosaveEnabled = editorPrefs.autosaveDelayMs > 0L
    val latestPerformSave by rememberUpdatedState(newValue = { performSave(silent = true) })
    DisposableEffect(lifecycleOwner, autosaveEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (autosaveEnabled && event == Lifecycle.Event.ON_PAUSE) {
                latestPerformSave()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(docVersion, editorPrefs.autosaveDelayMs) {
        val delayMs = editorPrefs.autosaveDelayMs
        if (autosaveEnabled && docVersion != savedVersion) {
            delay(delayMs)
            performSave(silent = true)
        }
    }

    fun applyTextChange(incoming: TextFieldValue) {
        if (foldedBlocks.isNotEmpty() && incoming.text != fieldValue.text) {

            val oldText = fieldValue.text
            val newText = incoming.text
            var prefix = 0
            val minLen = minOf(oldText.length, newText.length)
            while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
            var oldEnd = oldText.length
            var newEnd = newText.length
            while (oldEnd > prefix && newEnd > prefix && oldText[oldEnd - 1] == newText[newEnd - 1]) {
                oldEnd--
                newEnd--
            }
            val expanded = EditorFoldEngine.expandAll(oldText, foldedBlocks)
            val beforeLines = oldText.substring(0, prefix).count { it == '\n' }
            var hiddenCharsBefore = 0
            for ((foldLine, hiddenLines) in foldedBlocks) {
                if (foldLine < beforeLines) {
                    hiddenCharsBefore -= EditorFoldEngine.FOLD_MARKER.length
                    for (hl in hiddenLines) hiddenCharsBefore += hl.length + 1
                }
            }
            val mappedStart = (prefix + hiddenCharsBefore).coerceIn(0, expanded.length)
            val mappedEnd = (oldEnd + hiddenCharsBefore).coerceIn(mappedStart, expanded.length)
            val inserted = newText.substring(prefix, newEnd)
            val finalText = expanded.substring(0, mappedStart) + inserted + expanded.substring(mappedEnd)
            val finalCursor = (mappedStart + inserted.length).coerceIn(0, finalText.length)
            val restoredVal = TextFieldValue(text = finalText, selection = TextRange(finalCursor))
            foldedBlocks = emptyMap()
            undoManager.recordChange(restoredVal)
            docVersion++
            fieldValue = restoredVal
            syncUndoFlags()
            return
        }

        val processed = EditorSmartInput.processTextChange(
            previous = fieldValue,
            incoming = incoming,
            language = language,
            indentUnit = editorPrefs.indentString(),
            autoIndent = editorPrefs.autoIndent,
            autoCloseBrackets = editorPrefs.autoCloseBrackets,
            autoCloseTags = editorPrefs.autoCloseTags,
        )
        val textChanged = processed.text != fieldValue.text
        if (textChanged) {
            undoManager.recordChange(processed)
            docVersion++
        }
        if (processed.selection != fieldValue.selection) {
            followEndFor = processed.selection.takeIf { !it.collapsed && it.end != fieldValue.selection.end }
        }
        fieldValue = processed
        syncUndoFlags()
    }

    fun insertAtCursor(snippet: String) {
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
        val start = fieldValue.selection.min.coerceIn(0, fieldValue.text.length)
        val end = fieldValue.selection.max.coerceIn(start, fieldValue.text.length)
        val nextText = fieldValue.text.substring(0, start) + snippet + fieldValue.text.substring(end)
        val nextVal = TextFieldValue(
            text = nextText,
            selection = TextRange(start + snippet.length),
        )
        undoManager.recordChange(nextVal, nowMs = System.currentTimeMillis() + 500L)
        docVersion++
        fieldValue = nextVal
        syncUndoFlags()
    }

    fun expandedOffset(value: Int): Int {
        var result = value
        for ((header, hidden) in foldedBlocks) {
            val end = logicalLineStarts.getOrNull(header + 1)?.minus(1) ?: fieldValue.text.length
            val start = end - EditorFoldEngine.FOLD_MARKER.length
            if (value >= end) {
                result += hidden.sumOf { it.length + 1 } - EditorFoldEngine.FOLD_MARKER.length
            } else if (value > start) {
                result -= value - start
            }
        }
        return result
    }

    val clipboard = LocalClipboardManager.current
    fun cutSelection() {
        val selection = fieldValue.selection
        if (selection.collapsed) return
        val start = expandedOffset(selection.min)
        val end = expandedOffset(selection.max)
        if (start == end) return
        val text = canonicalFullText()
        try {
            clipboard.setText(AnnotatedString(text.substring(start, end)))
        } catch (e: RuntimeException) {
            showToast("剪切失败")
            return
        }
        foldedBlocks = emptyMap()
        fieldValue = TextFieldValue(text, TextRange(start, end))
        insertAtCursor("")
    }

    fun focusEditorAtEnd() {
        onRequestShowImeWindowMode()
        editorFocusRequester.requestFocus()
        fieldValue = fieldValue.copy(selection = TextRange(fieldValue.text.length))
        keyboardController?.show()
    }

    fun scrollToOffsetExact(offset: Int) {
        if (offset !in window.start..window.end) {
            moveWindow(offset, with(density) { 48.dp.toPx() })
            return
        }
        val layout = textLayoutResult ?: return
        if (layout.lineCount <= 0) return
        val safe = window.originalToTransformed(offset).coerceAtMost(layout.layoutInput.text.length)
        val rect = runCatching { layout.getCursorRect(safe) }.getOrNull() ?: return
        coroutineScope.launch {
            val targetPx = (rect.top - with(density) { 48.dp.toPx() }).roundToInt().coerceAtLeast(0)
            verticalScroll.animateScrollTo(targetPx.coerceAtMost(verticalScroll.maxValue.coerceAtLeast(0)))
        }
    }

    fun jumpToMatch(index: Int) {
        if (searchMatches.isEmpty()) return
        val wrapped = ((index % searchMatches.size) + searchMatches.size) % searchMatches.size
        activeMatchIndex = wrapped
        val range = searchMatches[wrapped]
        followEndFor = null
        fieldValue = fieldValue.copy(selection = TextRange(range.first, range.last + 1))
        scrollToOffsetExact(range.first)
    }

    fun openSearchBar() {
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
        if (!fieldValue.selection.collapsed) {
            val s = fieldValue.selection.min.coerceIn(0, fieldValue.text.length)
            val e = fieldValue.selection.max.coerceIn(s, fieldValue.text.length)
            val selected = fieldValue.text.substring(s, e)
            if (selected.isNotEmpty() && !selected.contains('\n')) {
                searchQuery = selected
            }
        }
        showSearchBar = true
        activeMatchIndex = 0
        coroutineScope.launch {
            delay(40L)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    fun closeSearchBar() {
        showSearchBar = false
        showSearchOptions = false
        searchQuery = ""
        runCatching { editorFocusRequester.requestFocus() }
    }

    fun replaceCurrentMatch() {
        if (searchMatches.isEmpty() || safeActiveMatchIndex !in searchMatches.indices) return
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
        val range = searchMatches[safeActiveMatchIndex]
        val (updated, nextCursor) = editorHighlighter.replaceMatchAt(
            text = fieldValue.text,
            range = range,
            replacement = replaceQuery,
            options = searchOptions,
            query = searchQuery,
        )
        val nextVal = TextFieldValue(text = updated, selection = TextRange(nextCursor))
        undoManager.recordChange(nextVal, nowMs = System.currentTimeMillis() + 500L)
        docVersion++
        fieldValue = nextVal
        syncUndoFlags()
    }

    fun replaceAllCurrentMatches() {
        if (searchMatches.isEmpty()) return
        if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
        val count = searchMatches.size
        val updated = editorHighlighter.replaceAllMatches(
            text = fieldValue.text,
            matches = searchMatches,
            replacement = replaceQuery,
            options = searchOptions,
            query = searchQuery,
        )
        val nextVal = TextFieldValue(
            text = updated,
            selection = TextRange(fieldValue.selection.start.coerceIn(0, updated.length)),
        )
        undoManager.recordChange(nextVal, nowMs = System.currentTimeMillis() + 500L)
        docVersion++
        fieldValue = nextVal
        syncUndoFlags()
        showToast("已替换 $count 处")
    }

    fun toggleFoldAtDisplayedLine(lineIdx: Int) {
        val result = EditorFoldEngine.foldAt(
            displayedText = fieldValue.text,
            foldedBlocks = foldedBlocks,
            headerLineIdx = lineIdx,
            tabSize = editorPrefs.tabSize,
        ) ?: return
        val (nextText, nextFolds) = result
        foldedBlocks = nextFolds
        val safeCursor = fieldValue.selection.start.coerceIn(0, nextText.length)
        fieldValue = fieldValue.copy(text = nextText, selection = TextRange(safeCursor))
    }

    fun closePreview() {
        val origin = previewOrigin ?: return
        previewOrigin = null
        fieldValue = fieldValue.copy(selection = origin.selection)
        coroutineScope.launch {
            verticalScroll.scrollTo(origin.y)
            horizontalScroll.scrollTo(origin.x)
        }
    }

    fun requestClose() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        if (isDirty) {
            showUnsavedConfirm = true
        } else {
            onLockImeHidden()
            onClose()
        }
    }

    BackHandler(enabled = true) {
        when {
            showUnsavedConfirm -> showUnsavedConfirm = false
            previewOrigin != null -> closePreview()
            showSearchBar -> closeSearchBar()
            else -> requestClose()
        }
    }

    val context = LocalContext.current
    var gutterTypeface by remember { mutableStateOf(EditorFont.cached ?: AndroidTypeface.MONOSPACE) }
    LaunchedEffect(context) {
        try {
            gutterTypeface = withContext(Dispatchers.IO) { EditorFont.load(context) }
        } catch (e: IOException) {
            showToast("字体加载失败，已使用系统字体")
        }
    }
    val editorFontFamily = remember(gutterTypeface) {
        FontFamily(gutterTypeface)
    }
    val fontSizeDp = editorPrefs.fontSizeSp.coerceIn(10f, 20f)
    val lineHeightMultiplier = editorPrefs.lineHeightMultiplier.coerceIn(1.15f, 2.2f)
    val fontSizePx = with(density) { fontSizeDp.dp.toPx() }
    val fontSizeSp = with(density) { fontSizeDp.dp.toSp() }
    val lineHeightSp = with(density) { (fontSizeDp * lineHeightMultiplier).dp.toSp() }

    val editorTextStyle = remember(editorFontFamily, fontSizeSp, lineHeightSp) {
        TextStyle(
            color = editorHighlighter.palette.foreground,
            fontFamily = editorFontFamily,
            fontSize = fontSizeSp,
            lineHeight = lineHeightSp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
        )
    }

    val gutterPaint = remember(fontSizePx, gutterTypeface) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            typeface = gutterTypeface
            textSize = fontSizePx
            color = EditorColors.TextMuted.toArgb()
            textAlign = AndroidPaint.Align.RIGHT
        }
    }
    val gutterActivePaint = remember(fontSizePx, gutterTypeface) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            typeface = AndroidTypeface.create(gutterTypeface, AndroidTypeface.BOLD)
            textSize = fontSizePx
            color = EditorColors.TextPrimary.toArgb()
            textAlign = AndroidPaint.Align.RIGHT
        }
    }
    val gutterFoldedPaint = remember(fontSizePx, gutterTypeface) {
        AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
            typeface = AndroidTypeface.create(gutterTypeface, AndroidTypeface.BOLD)
            textSize = fontSizePx
            color = EditorColors.AccentPurple.toArgb()
            textAlign = AndroidPaint.Align.RIGHT
        }
    }
    val gutterDigitWidthPx = remember(gutterPaint) { gutterPaint.measureText("0").coerceAtLeast(1f) }
    val gutterFontMetrics = remember(gutterPaint) { gutterPaint.fontMetrics }

    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    val isImeVisible = WindowInsets.isImeVisible

    val configuration = LocalConfiguration.current
    val initialBodyW = with(density) { configuration.screenWidthDp.dp.toPx().toInt().coerceAtLeast(360) }
    val initialBodyH = with(density) { (configuration.screenHeightDp - 120).coerceAtLeast(360).dp.toPx().toInt() }
    var bodyWidthPx by remember(documentId, initialBodyW) { mutableIntStateOf(initialBodyW) }
    var bodyHeightPx by remember(documentId, initialBodyH) { mutableIntStateOf(initialBodyH) }
    val bottomToolbarHeightDp = 40.dp
    val bottomToolbarPx = with(density) { bottomToolbarHeightDp.toPx() }
    var bottomOverlayHeightPx by remember(documentId) { mutableIntStateOf(bottomToolbarPx.roundToInt()) }
    var settledImeOcclusionPx by remember(documentId) { mutableIntStateOf(0) }
    val topPaddingDp = 4.dp
    val topPaddingPx = with(density) { topPaddingDp.toPx() }
    val topMarginPx = with(density) { 12.dp.toPx() }
    val bottomMarginPx = with(density) { 20.dp.toPx() }

    var caretVisible by remember(documentId) { mutableStateOf(true) }
    LaunchedEffect(editorFocused, fieldValue.selection, fieldValue.text) {
        if (!editorFocused || !fieldValue.selection.collapsed) {
            caretVisible = false
            return@LaunchedEffect
        }
        caretVisible = true
        while (true) {
            delay(530L)
            caretVisible = !caretVisible
        }
    }

    LaunchedEffect(density) {
        snapshotFlow {
            (imeInsets.getBottom(density) - navInsets.getBottom(density)).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collectLatest { occlusion ->
                if (occlusion == 0) {
                    settledImeOcclusionPx = 0
                } else {
                    delay(80L)
                    settledImeOcclusionPx = occlusion
                }
            }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        val layout = textLayoutResult ?: return@LifecycleEventEffect
        val scroll = previewOrigin?.y ?: verticalScroll.value
        val line = layout.getLineForVerticalPosition(scroll - topPaddingPx)
        val offset = window.transformedToOriginal(layout.getLineStart(line))
        onPause(EditorPosition(
            expandedOffset(offset), layout.getLineTop(line) + topPaddingPx - scroll,
            previewOrigin?.x ?: horizontalScroll.value, expandedOffset(fieldValue.selection.start),
        ))
    }

    var restoringPosition by remember(documentId) { mutableStateOf(initialPosition != null) }
    LaunchedEffect(activeOffset, fieldValue.text) {
        if (restoringPosition) {
            restoringPosition = false
            return@LaunchedEffect
        }
        val cursor = activeOffset
        if (previewOrigin == null && cursor !in window.start..window.end && pendingScroll?.offset != cursor) {
            moveWindow(cursor, topMarginPx)
        }
    }

    LaunchedEffect(window, textLayoutResult, bodyHeightPx, windowed, logicalLineStarts, wordWrap, previewOrigin) {
        if (previewOrigin != null) return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect
        val rendered = layout.layoutInput.text.text
        if (rendered.length != window.end - window.start) return@LaunchedEffect
        if (windowed && !fieldValue.text.regionMatches(window.start, rendered, 0, rendered.length)) {
            return@LaunchedEffect
        }
        if (!windowed) return@LaunchedEffect
        snapshotFlow { verticalScroll.value }.collect { scroll ->
            val margin = bodyHeightPx / 2
            val nearStart = window.start > 0 && scroll < margin
            val nearEnd = window.end < fieldValue.text.length && scroll + bodyHeightPx + margin >= layout.size.height
            if (pendingScroll == null && (nearStart || nearEnd)) {
                val top = scroll - topPaddingPx
                fun lineStart(y: Float) = window.transformedToOriginal(layout.getLineStart(layout.getLineForVerticalPosition(y)))
                val focus = lineStart(if (nearEnd) top + bodyHeightPx else top)
                var next = EditorWindow.around(fieldValue.text, logicalLineStarts, focus, wordWrap)
                if (nearEnd && next.end > window.end) {
                    val start = minOf(next.start, lineStart(top - bodyHeightPx))
                    val aligned = layout.getLineStart(layout.getLineForOffset(window.originalToTransformed(start)))
                    next = next.copy(start = window.transformedToOriginal(aligned))
                } else if (nearStart && next.start < window.start) {
                    next = next.copy(end = maxOf(next.end, lineStart(top + bodyHeightPx * 2)))
                } else return@collect
                val line = layout.getLineForVerticalPosition(top)
                val anchor = window.transformedToOriginal(layout.getLineStart(line))
                windowAnchor = focus
                pendingScroll = ScrollAnchor(anchor, layout.getLineTop(line) - top, scroll)
                currentWindow = next
            }
        }
    }

    LaunchedEffect(activeOffset, settledImeOcclusionPx, bottomOverlayHeightPx, editorFocused) {
        if (!editorFocused || previewOrigin != null) return@LaunchedEffect
        if (activeOffset !in currentWindow.start..currentWindow.end) return@LaunchedEffect
        val rect = snapshotFlow {
            val visible = currentWindow
            val layout = textLayoutResult
            if (pendingScroll == null && layout != null && layout.layoutInput.text.length == visible.end - visible.start) {
                layout.getCursorRect(visible.originalToTransformed(activeOffset))
            } else null
        }.filterNotNull().first()
        val visibleHeight = bodyHeightPx - settledImeOcclusionPx - bottomOverlayHeightPx
        if (visibleHeight <= 0) return@LaunchedEffect

        val top = rect.top + topPaddingPx - topMarginPx
        val bottom = rect.bottom + topPaddingPx + bottomMarginPx
        val y = verticalScroll.value
        when {
            top < y -> verticalScroll.scrollTo(top.roundToInt())
            bottom > y + visibleHeight -> verticalScroll.scrollTo((bottom - visibleHeight).roundToInt())
        }
        if (!wordWrap && horizontalScroll.viewportSize > 0) {
            val x = horizontalScroll.value
            val width = horizontalScroll.viewportSize
            val inset = with(density) { 6.dp.toPx() }
            val right = rect.right + 2 * inset
            when {
                rect.left < x -> horizontalScroll.scrollTo(rect.left.roundToInt())
                right > x + width -> horizontalScroll.scrollTo((right - width).roundToInt())
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EditorColors.SurfaceContainer),
    ) {

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            EditorTopHeader(
                fileName = fileName,
                currentLine = activeRealLineNumber,
                currentCol = activeColumnNumber,
                totalLines = totalRealLineCount,
                isDirty = isDirty,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(EditorColors.Background)
                    .onSizeChanged { size ->
                        if (size.width > 0 && size.width != bodyWidthPx) bodyWidthPx = size.width
                        if (size.height > 0 && size.height != bodyHeightPx) bodyHeightPx = size.height
                    },
            ) {
                val viewportWidthDp = with(density) { bodyWidthPx.coerceAtLeast(360).toDp() }
                val viewportHeightDp = with(density) { bodyHeightPx.coerceAtLeast(480).toDp() }
                val viewportHeightPx = bodyHeightPx.toFloat().coerceAtLeast(480f)

                val occlusionSpacerDp = with(density) { (settledImeOcclusionPx + bottomOverlayHeightPx).toDp() }
                val scrollPastEndDp = occlusionSpacerDp + (viewportHeightDp * 0.35f).coerceAtLeast(120.dp)

                val showGutter = editorPrefs.showLineNumbers
                val maxLineDigits = totalRealLineCount.toString().length.coerceAtLeast(1)
                val gutterWidthDp = if (showGutter) {
                    val exactDigitsDp = with(density) { (maxLineDigits * gutterDigitWidthPx).toDp() }
                    exactDigitsDp + 5.dp
                } else {
                    0.dp
                }
                val dividerWidthDp = if (showGutter) 0.75.dp else 0.dp
                val codeAreaWidthDp = (viewportWidthDp - gutterWidthDp - dividerWidthDp).coerceAtLeast(180.dp)

                if (showGutter) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .width(gutterWidthDp)
                                .fillMaxHeight()
                                .background(EditorColors.SurfaceContainer),
                        )
                        Box(
                            modifier = Modifier
                                .width(dividerWidthDp)
                                .fillMaxHeight()
                                .background(EditorColors.SurfaceBorder.copy(alpha = 0.65f)),
                        )
                    }
                }

                val bandHeight = viewportHeightPx / 2
                val drawTop by remember(verticalScroll, bandHeight) {
                    derivedStateOf { (verticalScroll.value / bandHeight).toInt() * bandHeight - 80f }
                }
                val drawHeight = viewportHeightPx + bandHeight + 160f
                val measuredContentHeightDp = with(density) {
                    val textHeightPx = textLayoutResult?.size?.height ?: 0
                    max(textHeightPx.toFloat(), viewportHeightPx).toDp()
                }
                val totalScrollableHeightDp = measuredContentHeightDp + topPaddingDp + scrollPastEndDp

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .layout { measurable, constraints ->
                            val child = measurable.measure(constraints)
                            val restore = pendingScroll
                            if (restore != null && currentWindow == window) {
                                val result = textLayoutResult
                                if (result != null && result.layoutInput.text.length == window.end - window.start) {
                                    val line = result.getLineForOffset(window.originalToTransformed(restore.offset))
                                    val target = result.getLineTop(line) + topPaddingPx - restore.screenY
                                    verticalScroll.dispatchRawDelta(target - (restore.scrollAtCapture ?: verticalScroll.value))
                                    pendingScroll = null
                                }
                            }
                            layout(child.width, child.height) { child.placeRelative(0, 0) }
                        }
                        .verticalScroll(verticalScroll, enabled = previewOrigin == null),
                ) {
                    if (showGutter) {
                        val gutterWidthPx = with(density) { gutterWidthDp.toPx() }
                        val numberRightPadPx = with(density) { 2.5.dp.toPx() }

                        Canvas(
                            modifier = Modifier
                                .width(gutterWidthDp)
                                .height(totalScrollableHeightDp)
                                .pointerInput(
                                    editorPrefs.codeFolding,
                                    foldedBlocks,
                                    foldableEndLines,
                                    logicalLineStarts,
                                    window,
                                    textLayoutResult,
                                ) {
                                    detectTapGestures { tapOffset ->
                                        val layout = textLayoutResult ?: return@detectTapGestures
                                        if (layout.lineCount <= 0) return@detectTapGestures
                                        val yInText = tapOffset.y - topPaddingPx
                                        if (yInText < 0f) return@detectTapGestures
                                        val tappedVisual = layout.getLineForVerticalPosition(yInText)
                                            .coerceIn(0, layout.lineCount - 1)
                                        val tappedOffset = layout.getLineStart(tappedVisual)
                                        val tappedLogicalLine = logicalLineStarts.logicalLineAt(window.transformedToOriginal(tappedOffset))
                                        val isFoldableOrFolded = tappedLogicalLine in foldedBlocks ||
                                            tappedLogicalLine in foldableEndLines
                                        if (editorPrefs.codeFolding && isFoldableOrFolded) {
                                            toggleFoldAtDisplayedLine(tappedLogicalLine)
                                        } else {
                                            onRequestShowImeWindowMode()
                                            editorFocusRequester.requestFocus()
                                            fieldValue = fieldValue.copy(
                                                selection = TextRange(logicalLineStarts[tappedLogicalLine]),
                                            )
                                            keyboardController?.show()
                                        }
                                    }
                                },
                        ) {
                            val layout = textLayoutResult ?: return@Canvas
                            if (layout.lineCount <= 0) return@Canvas
                            val visTop = drawTop
                            val visBottom = visTop + drawHeight
                            val textLen = layout.layoutInput.text.length
                            val maxVisualLine = layout.lineCount - 1

                            if (activeDisplayedLineIdx in firstWindowLine..lastWindowLine) {
                                val startOff = (logicalLineStarts[activeDisplayedLineIdx] - window.start).coerceIn(0, textLen)
                                val endOff = if (activeDisplayedLineIdx + 1 < logicalLineStarts.size) {
                                    (logicalLineStarts[activeDisplayedLineIdx + 1] - window.start - 1).coerceIn(startOff, textLen)
                                } else {
                                    textLen
                                }
                                val vStart = layout.getLineForOffset(startOff).coerceIn(0, maxVisualLine)
                                val vEnd = layout.getLineForOffset(endOff).coerceIn(vStart, maxVisualLine)
                                val bandTop = layout.getLineTop(vStart) + topPaddingPx
                                val bandBottom = layout.getLineBottom(vEnd) + topPaddingPx
                                drawRect(
                                    color = EditorColors.SurfaceTopHighlight,
                                    topLeft = Offset(0f, bandTop),
                                    size = Size(size.width, (bandBottom - bandTop).coerceAtLeast(1f)),
                                )
                            }

                            val firstVisualLine = layout.getLineForVerticalPosition(visTop - topPaddingPx)
                                .coerceIn(0, maxVisualLine)
                            val firstOffset = layout.getLineStart(firstVisualLine)

                            val firstNumber = (logicalLineStarts.logicalLineAt(window.start + firstOffset) - 1).coerceAtLeast(firstWindowLine)
                            for (i in firstNumber..lastWindowLine) {
                                if (logicalLineStarts[i] < window.start) continue
                                val startOff = (logicalLineStarts[i] - window.start).coerceAtMost(textLen)
                                val vLine = layout.getLineForOffset(startOff).coerceIn(0, maxVisualLine)
                                val lineTop = layout.getLineTop(vLine) + topPaddingPx
                                val lineBottom = layout.getLineBottom(vLine) + topPaddingPx
                                if (lineBottom < visTop) continue
                                if (lineTop > visBottom) break

                                val isFolded = editorPrefs.codeFolding && i in foldedBlocks
                                val isActiveLine = i == activeDisplayedLineIdx
                                val numStr = realLineNumbers.getOrElse(i) { i + 1 }.toString()
                                val paint = when {
                                    isFolded -> gutterFoldedPaint
                                    isActiveLine -> gutterActivePaint
                                    else -> gutterPaint
                                }
                                val centerY = (lineTop + lineBottom) * 0.5f
                                val baselineY = centerY - (gutterFontMetrics.ascent + gutterFontMetrics.descent) * 0.5f
                                drawContext.canvas.nativeCanvas.drawText(
                                    numStr,
                                    gutterWidthPx - numberRightPadPx,
                                    baselineY,
                                    paint,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(dividerWidthDp))
                    }

                    val emptyAreaInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (!wordWrap) {
                                    Modifier.horizontalScroll(horizontalScroll, enabled = previewOrigin == null)
                                } else {
                                    Modifier
                                },
                            )
                            .defaultMinSize(minWidth = codeAreaWidthDp, minHeight = totalScrollableHeightDp)
                            .drawBehind {
                                val layout = textLayoutResult ?: return@drawBehind
                                if (layout.lineCount <= 0) return@drawBehind
                                if (activeDisplayedLineIdx !in firstWindowLine..lastWindowLine) return@drawBehind
                                val textLen = layout.layoutInput.text.length
                                val maxVisualLine = layout.lineCount - 1
                                val startOff = (logicalLineStarts[activeDisplayedLineIdx] - window.start).coerceIn(0, textLen)
                                val endOff = if (activeDisplayedLineIdx + 1 < logicalLineStarts.size) {
                                    (logicalLineStarts[activeDisplayedLineIdx + 1] - window.start - 1).coerceIn(startOff, textLen)
                                } else {
                                    textLen
                                }
                                val vStart = layout.getLineForOffset(startOff).coerceIn(0, maxVisualLine)
                                val vEnd = layout.getLineForOffset(endOff).coerceIn(vStart, maxVisualLine)
                                val bandTop = layout.getLineTop(vStart) + topPaddingPx
                                val bandBottom = layout.getLineBottom(vEnd) + topPaddingPx
                                drawRect(
                                    color = EditorColors.SurfaceTopHighlight.copy(alpha = 0.62f),
                                    topLeft = Offset(0f, bandTop),
                                    size = Size(size.width, (bandBottom - bandTop).coerceAtLeast(1f)),
                                )
                            }
                            .clickable(
                                interactionSource = emptyAreaInteraction,
                                indication = null,
                                onClick = { focusEditorAtEnd() },
                            )
                            .padding(
                                start = 6.dp,
                                end = if (wordWrap) 2.dp else 52.dp,
                                top = topPaddingDp,
                                bottom = scrollPastEndDp,
                            ),
                    ) {
                        val selectionColors = remember(fieldValue.selection.collapsed) {
                            TextSelectionColors(
                                handleColor = if (fieldValue.selection.collapsed) {
                                    Color.Transparent
                                } else {
                                    EditorColors.AccentBlue.copy(alpha = 0.85f)
                                },
                                backgroundColor = EditorColors.AccentBlue.copy(alpha = 0.30f),
                            )
                        }
                        EditorInput(selectionColors, ::cutSelection) { inputModifier ->
                            BasicTextField(
                                value = inputValue,
                                onValueChange = ::applyTextChange,
                                modifier = inputModifier
                                    .then(
                                        if (wordWrap) {
                                            Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = viewportHeightDp)
                                        } else {
                                            Modifier.defaultMinSize(
                                                minWidth = (codeAreaWidthDp - 58.dp).coerceAtLeast(160.dp),
                                                minHeight = viewportHeightDp,
                                            )
                                        },
                                    )
                                    .drawWithContent {
                                        val top = drawTop - topPaddingPx
                                        clipRect(top = top, bottom = top + drawHeight) {
                                            this@drawWithContent.drawContent()
                                        }
                                        if (caretVisible && editorFocused && fieldValue.selection.collapsed &&
                                            fieldValue.selection.start in window.start..window.end
                                        ) {
                                            val layout = textLayoutResult ?: return@drawWithContent
                                            if (layout.lineCount <= 0) return@drawWithContent
                                            val pos = window.originalToTransformed(fieldValue.selection.start).coerceAtMost(layout.layoutInput.text.length)
                                            val rect = runCatching { layout.getCursorRect(pos) }.getOrNull()
                                                ?: return@drawWithContent
                                            val caretH = (fontSizePx * 1.18f)
                                                .coerceAtMost(rect.height.coerceAtLeast(1f))
                                                .coerceAtLeast(1f)
                                            val caretTop = rect.top + (rect.height - caretH) * 0.5f
                                            drawRect(
                                                color = editorHighlighter.palette.cursor,
                                                topLeft = Offset(rect.left, caretTop),
                                                size = Size(1.4.dp.toPx(), caretH),
                                            )
                                        }
                                    }
                                    .focusRequester(editorFocusRequester)
                                    .onFocusChanged { state ->
                                        editorFocused = state.isFocused
                                        if (state.isFocused) {
                                            onRequestShowImeWindowMode()
                                        }
                                    },
                                textStyle = editorTextStyle,
                                cursorBrush = SolidColor(Color.Transparent),
                                visualTransformation = visualTransformation,
                                keyboardOptions = KeyboardOptions(
                                    autoCorrectEnabled = false,
                                    keyboardType = KeyboardType.Text,
                                ),
                                onTextLayout = { layout -> textLayoutResult = layout },
                            )
                        }
                    }
                }

                val scrolling = verticalScroll.isScrollInProgress
                val thumbAlpha by animateFloatAsState(
                    targetValue = if (scrolling) 0.72f else 0f,
                    animationSpec = if (scrolling) tween(60) else tween(280, delayMillis = 450),
                    label = "编辑器滚动条",
                )
                Canvas(Modifier.align(Alignment.CenterEnd).width(2.dp).fillMaxHeight().graphicsLayer()) {
                    if (thumbAlpha <= 0f) return@Canvas
                    val visible = size.height - settledImeOcclusionPx - bottomOverlayHeightPx
                    val content = (textLayoutResult?.size?.height ?: return@Canvas) + topPaddingPx
                    val range = verticalScroll.maxValue
                    if (visible <= 0f || content <= visible || range <= 0) return@Canvas
                    val height = (visible * visible / content).coerceAtLeast(24.dp.toPx()).coerceAtMost(visible)
                    val progress = if (windowed) {
                        (window.start + (window.end - window.start) * (verticalScroll.value.toFloat() / range)) / fieldValue.text.length
                    } else verticalScroll.value.toFloat() / range
                    val top = (visible - height) * progress
                    drawRoundRect(
                        color = EditorColors.TextMuted.copy(alpha = thumbAlpha),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, height),
                        cornerRadius = CornerRadius(size.width / 2),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .onSizeChanged { size ->
                    if (size.height > 0 && size.height != bottomOverlayHeightPx) {
                        bottomOverlayHeightPx = size.height
                    }
                }
                .graphicsLayer {
                    val imeBottom = imeInsets.getBottom(this)
                    val navBottom = navInsets.getBottom(this)
                    translationY = -max(0, imeBottom - navBottom).toFloat()
                },
        ) {
            val (prefix, suggestions) = completionResult
            AnimatedVisibility(
                visible = suggestions.isNotEmpty(),
                enter = expandVertically(tween(120)) + fadeIn(tween(110)),
                exit = shrinkVertically(tween(110)) + fadeOut(tween(100)),
            ) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EditorColors.SurfaceContainer)
                        .border(width = 0.8.dp, color = EditorColors.SurfaceBorder)
                        .padding(vertical = 5.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(suggestions, key = { it }) { word ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(CircleShape)
                                .background(EditorColors.SurfaceTopHighlight)
                                .border(1.dp, EditorColors.AccentBlue.copy(alpha = 0.55f), CircleShape)
                                .clickable(chipInteraction, null) {
                                    val rest = word.drop(prefix.length)
                                    if (rest.isNotEmpty()) insertAtCursor(rest)
                                }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = word,
                                style = TextStyle(
                                    color = EditorColors.AccentBlue,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = showSearchBar,
                enter = expandVertically(tween(150)) + fadeIn(tween(130)),
                exit = shrinkVertically(tween(140)) + fadeOut(tween(110)),
            ) {
                EditorSearchAndReplaceBar(
                    searchQuery = searchQuery,
                    replaceQuery = replaceQuery,
                    matchCount = searchMatches.size,
                    activeIndex = safeActiveMatchIndex,
                    options = searchOptions,
                    showOptions = showSearchOptions,
                    searchFocusRequester = searchFocusRequester,
                    onSearchQueryChange = {
                        searchQuery = it
                        activeMatchIndex = 0
                    },
                    onReplaceQueryChange = { replaceQuery = it },
                    onPrevious = { jumpToMatch(activeMatchIndex - 1) },
                    onNext = { jumpToMatch(activeMatchIndex + 1) },
                    onReplaceOne = ::replaceCurrentMatch,
                    onReplaceAll = ::replaceAllCurrentMatches,
                    onToggleOptions = { showSearchOptions = !showSearchOptions },
                    onOptionsChange = {
                        searchOptions = it
                        activeMatchIndex = 0
                    },
                    onClose = ::closeSearchBar,
                )
            }

            EditorBottomActionBar(
                searchActive = showSearchBar,
                previewSupported = previewKind != EditorPreviewKind.None,
                canUndo = undoAvailable,
                canRedo = redoAvailable,
                isDirty = isDirty,
                onSearchClick = {
                    if (showSearchBar) closeSearchBar() else openSearchBar()
                },
                onPreviewClick = {
                    if (previewKind == EditorPreviewKind.None) {
                        showToast("该文件类型暂不支持预览")
                    } else {
                        if (autosaveEnabled) performSave(silent = true)
                        previewOrigin = PreviewOrigin(fieldValue.selection, horizontalScroll.value, verticalScroll.value)
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                    }
                },
                onUndoClick = {
                    if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
                    undoManager.undo()?.let { restored ->
                        fieldValue = restored
                        docVersion++
                        syncUndoFlags()
                    }
                },
                onRedoClick = {
                    if (foldedBlocks.isNotEmpty()) expandAllFoldsKeepingCursor()
                    undoManager.redo()?.let { restored ->
                        fieldValue = restored
                        docVersion++
                        syncUndoFlags()
                    }
                },
                onSaveClick = { performSave(silent = false) },
            )
        }

        AnimatedVisibility(
            visible = localToast != null,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .graphicsLayer {
                    val imeBottom = imeInsets.getBottom(this)
                    val navBottom = navInsets.getBottom(this)
                    translationY = -max(0, imeBottom - navBottom).toFloat()
                }
                .padding(bottom = 52.dp),
        ) {
            FileActionToastPill(message = localToast.orEmpty())
        }

        if (previewOrigin != null) {
            if (previewKind == EditorPreviewKind.Markdown) {
                MarkdownPreview(
                    content = canonicalFullText(),
                    storage = storage,
                    path = documentPath,
                    editorStyle = editorTextStyle,
                    dirty = isDirty,
                    onClose = ::closePreview,
                )
            } else {
                WebPreviewOverlay(
                    fileName = fileName,
                    dirty = isDirty,
                    previewKind = previewKind,
                    content = canonicalFullText(),
                    onClose = ::closePreview,
                )
            }
        }

        if (showUnsavedConfirm) {
            AdaptiveBottomSheet(onDismiss = { showUnsavedConfirm = false }) { requestDismiss ->
                SheetTitleHeader(title = "未保存的更改")
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "离开前保存更改？",
                    style = TextStyle(
                        color = EditorColors.TextSecondary,
                        fontFamily = EditorColors.UiFontFamily,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Spacer(modifier = Modifier.height(16.dp))
                SheetDualActionButtons(
                    cancelLabel = "放弃更改",
                    confirmLabel = "保存退出",
                    onCancel = {
                        showUnsavedConfirm = false
                        onLockImeHidden()
                        onClose()
                    },
                    onConfirm = {
                        showUnsavedConfirm = false
                        performSave(silent = true, leave = true)
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                SheetSingleActionButton(
                    label = "继续编辑",
                    isPrimary = false,
                    onClick = requestDismiss,
                )
            }
        }
    }
}

@Composable
internal fun EditorTopHeader(
    fileName: String,
    currentLine: Int,
    currentCol: Int,
    totalLines: Int,
    isDirty: Boolean,
    subtitle: String? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = fileName,
                        style = TextStyle(
                            color = EditorColors.TextPrimary,
                            fontFamily = EditorColors.UiFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isDirty) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(EditorColors.AccentAmber),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle ?: "行 $currentLine/$totalLines 列 $currentCol",
                    style = TextStyle(
                        color = EditorColors.TextMuted,
                        fontFamily = EditorColors.UiFontFamily,
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(EditorColors.SurfaceBorder.copy(alpha = 0.72f)),
        )
    }
}

@Composable
private fun EditorSearchAndReplaceBar(
    searchQuery: String,
    replaceQuery: String,
    matchCount: Int,
    activeIndex: Int,
    options: EditorSearchOptions,
    showOptions: Boolean,
    searchFocusRequester: FocusRequester,
    onSearchQueryChange: (String) -> Unit,
    onReplaceQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplaceOne: () -> Unit,
    onReplaceAll: () -> Unit,
    onToggleOptions: () -> Unit,
    onOptionsChange: (EditorSearchOptions) -> Unit,
    onClose: () -> Unit,
) {
    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val optsInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }
    val repOneInteraction = remember { MutableInteractionSource() }
    val repAllInteraction = remember { MutableInteractionSource() }
    val noMatch = searchQuery.isNotEmpty() && matchCount == 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EditorColors.SurfaceContainer),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(EditorColors.SurfaceBorder.copy(alpha = 0.72f)),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(EditorColors.Background)
                        .border(1.dp, EditorColors.SurfaceBorder, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "查找",
                            style = TextStyle(
                                color = EditorColors.TextMuted,
                                fontFamily = EditorColors.UiFontFamily,
                                fontSize = 12.5.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester),
                        singleLine = true,
                        textStyle = TextStyle(
                            color = EditorColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        cursorBrush = SolidColor(EditorColors.AccentBlue),
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { onNext() }),
                    )
                }

                SearchNavIconButton(enabled = matchCount > 0, interaction = prevInteraction, onClick = onPrevious) { color ->
                    ChevronUpDownIcon(isUp = true, color = color, modifier = Modifier.size(13.dp))
                }
                SearchNavIconButton(enabled = matchCount > 0, interaction = nextInteraction, onClick = onNext) { color ->
                    ChevronUpDownIcon(isUp = false, color = color, modifier = Modifier.size(13.dp))
                }
                SearchNavIconButton(
                    enabled = true,
                    highlighted = showOptions || options.caseSensitive || options.wholeWord || options.regex,
                    interaction = optsInteraction,
                    onClick = onToggleOptions,
                ) { color ->
                    EditorGearIcon(color = color, modifier = Modifier.size(14.dp))
                }
                SearchNavIconButton(enabled = true, interaction = closeInteraction, onClick = onClose) { color ->
                    CloseCrossIcon(color = color, modifier = Modifier.size(12.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(EditorColors.Background)
                        .border(1.dp, EditorColors.SurfaceBorder, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (replaceQuery.isEmpty()) {
                        Text(
                            text = "替换为",
                            style = TextStyle(
                                color = EditorColors.TextMuted,
                                fontFamily = EditorColors.UiFontFamily,
                                fontSize = 12.5.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                    BasicTextField(
                        value = replaceQuery,
                        onValueChange = onReplaceQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = TextStyle(
                            color = EditorColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        cursorBrush = SolidColor(EditorColors.AccentBlue),
                        keyboardOptions = KeyboardOptions(
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { onReplaceOne() }),
                    )
                }

                SearchTextActionChip(
                    label = "替换",
                    enabled = matchCount > 0,
                    interaction = repOneInteraction,
                    onClick = onReplaceOne,
                )
                SearchTextActionChip(
                    label = "全替",
                    enabled = matchCount > 0,
                    interaction = repAllInteraction,
                    onClick = onReplaceAll,
                )
                Text(
                    text = if (matchCount == 0) "0/0" else "${activeIndex + 1}/$matchCount",
                    modifier = Modifier.widthIn(min = 38.dp),
                    textAlign = TextAlign.End,
                    style = TextStyle(
                        color = if (noMatch) EditorColors.DangerAccent else EditorColors.TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = if (noMatch) FontWeight.SemiBold else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }

            AnimatedVisibility(
                visible = showOptions,
                enter = expandVertically(tween(120)) + fadeIn(tween(100)),
                exit = shrinkVertically(tween(100)) + fadeOut(tween(90)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchOptionChip(
                        label = "区分大小写",
                        selected = options.caseSensitive,
                        onClick = { onOptionsChange(options.copy(caseSensitive = !options.caseSensitive)) },
                    )
                    SearchOptionChip(
                        label = "全词匹配",
                        selected = options.wholeWord,
                        onClick = { onOptionsChange(options.copy(wholeWord = !options.wholeWord)) },
                    )
                    SearchOptionChip(
                        label = "正则",
                        selected = options.regex,
                        onClick = { onOptionsChange(options.copy(regex = !options.regex)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchTextActionChip(
    label: String,
    enabled: Boolean,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) EditorColors.SurfaceTopHighlight else EditorColors.SurfaceContainer.copy(alpha = 0.5f))
            .border(
                width = 0.9.dp,
                color = if (enabled) EditorColors.AccentBlue.copy(alpha = 0.65f) else EditorColors.SurfaceBorder.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(interaction, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (enabled) EditorColors.AccentBlue else EditorColors.TextMuted,
                fontFamily = EditorColors.UiFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun SearchOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .height(26.dp)
            .clip(CircleShape)
            .background(if (selected) EditorColors.SurfaceTopHighlight else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) EditorColors.AccentBlue else EditorColors.SurfaceBorder,
                shape = CircleShape,
            )
            .clickable(interaction, null, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (selected) EditorColors.AccentBlue else EditorColors.TextSecondary,
                fontFamily = EditorColors.UiFontFamily,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun SearchNavIconButton(
    enabled: Boolean,
    highlighted: Boolean = false,
    interaction: MutableInteractionSource,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val color = when {
        !enabled -> EditorColors.TextMuted
        highlighted -> EditorColors.AccentBlue
        else -> EditorColors.TextPrimary
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(EditorColors.SurfaceTopHighlight.copy(alpha = if (enabled) 0.9f else 0.45f))
            .border(
                width = 0.9.dp,
                color = if (highlighted) EditorColors.AccentBlue.copy(alpha = 0.7f) else EditorColors.SurfaceBorder,
                shape = CircleShape,
            )
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon(color)
    }
}

@Composable
private fun EditorBottomActionBar(
    searchActive: Boolean,
    previewSupported: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    isDirty: Boolean,
    onSearchClick: () -> Unit,
    onPreviewClick: () -> Unit,
    onUndoClick: () -> Unit,
    onRedoClick: () -> Unit,
    onSaveClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(EditorColors.SurfaceBorder.copy(alpha = 0.72f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .background(EditorColors.SurfaceContainer)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            EditorToolButton(
                enabled = true,
                highlighted = searchActive,
                highlightColor = EditorColors.AccentBlue,
                onClick = onSearchClick,
            ) { color -> SearchLensIcon(color, Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = true,
                highlighted = previewSupported,
                highlightColor = EditorColors.AccentPurple,
                muted = !previewSupported,
                onClick = onPreviewClick,
            ) { color -> PreviewPlayIcon(color, Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = canUndo,
                onClick = onUndoClick,
            ) { color -> UndoRedoIcon(isUndo = true, color = color, modifier = Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = canRedo,
                onClick = onRedoClick,
            ) { color -> UndoRedoIcon(isUndo = false, color = color, modifier = Modifier.size(19.dp)) }

            EditorToolButton(
                enabled = isDirty,
                highlighted = isDirty,
                highlightColor = EditorColors.AccentBlue,
                showBadgeDot = isDirty,
                onClick = onSaveClick,
            ) { color -> SaveDiskIcon(color, Modifier.size(19.dp)) }
        }
    }
}

@Composable
private fun EditorToolButton(
    enabled: Boolean,
    highlighted: Boolean = false,
    highlightColor: Color = EditorColors.AccentBlue,
    muted: Boolean = false,
    showBadgeDot: Boolean = false,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val contentColor = when {
        !enabled || muted -> EditorColors.TextMuted.copy(alpha = 0.65f)
        highlighted -> highlightColor
        else -> EditorColors.TextPrimary
    }

    Box(
        modifier = Modifier
            .width(58.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .clickable(interaction, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box {
            icon(contentColor)
            if (showBadgeDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(EditorColors.AccentAmber),
                )
            }
        }
    }
}

@Composable
fun EditorLiveSettingsSheet(
    prefs: EditorPreferences,
    onUpdate: (EditorPreferences) -> Unit,
    onDismiss: () -> Unit,
) = MaterialTheme(colorScheme = AppColors.lightScheme) {
    var draftPrefs by remember(prefs) { mutableStateOf(prefs) }
    val settingsScrollState = rememberScrollState()

    AdaptiveBottomSheet(onDismiss = onDismiss, fullHeight = true) { requestDismiss ->
        SheetTitleHeader(title = "编辑器设置")
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "适用于所有文件",
            style = TextStyle(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 11.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(settingsScrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EditorOptionStepperRow(
                label = "字号",
                valueText = "${draftPrefs.fontSizeSp.roundToInt()} px",
                canDecrease = draftPrefs.fontSizeSp > 10f,
                canIncrease = draftPrefs.fontSizeSp < 20f,
                onDecrease = { draftPrefs = draftPrefs.copy(fontSizeSp = (draftPrefs.fontSizeSp - 1f).coerceAtLeast(10f)) },
                onIncrease = { draftPrefs = draftPrefs.copy(fontSizeSp = (draftPrefs.fontSizeSp + 1f).coerceAtMost(20f)) },
            )
            EditorOptionStepperRow(
                label = "行高倍率",
                valueText = String.format(java.util.Locale.US, "%.2f×", draftPrefs.lineHeightMultiplier),
                canDecrease = draftPrefs.lineHeightMultiplier > 1.16f,
                canIncrease = draftPrefs.lineHeightMultiplier < 2.19f,
                onDecrease = {
                    val next = ((draftPrefs.lineHeightMultiplier - 0.05f) * 100f).roundToInt() / 100f
                    draftPrefs = draftPrefs.copy(lineHeightMultiplier = next.coerceAtLeast(1.15f))
                },
                onIncrease = {
                    val next = ((draftPrefs.lineHeightMultiplier + 0.05f) * 100f).roundToInt() / 100f
                    draftPrefs = draftPrefs.copy(lineHeightMultiplier = next.coerceAtMost(2.2f))
                },
            )
            EditorSegmentedChoiceRow(
                label = "Tab 宽度",
                options = listOf(2 to "2", 4 to "4", 8 to "8"),
                selected = draftPrefs.tabSize,
                onSelect = { draftPrefs = draftPrefs.copy(tabSize = it) },
            )
            EditorSegmentedChoiceRow(
                label = "自动保存",
                options = listOf(0L to "关闭", 1500L to "1.5s", 2000L to "2s", 3000L to "3s"),
                selected = draftPrefs.autosaveDelayMs,
                onSelect = { draftPrefs = draftPrefs.copy(autosaveDelayMs = it) },
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            EditorBooleanToggleRow("自动换行", draftPrefs.wordWrap) { draftPrefs = draftPrefs.copy(wordWrap = it) }
            EditorBooleanToggleRow("显示行号", draftPrefs.showLineNumbers) { draftPrefs = draftPrefs.copy(showLineNumbers = it) }
            EditorBooleanToggleRow("代码折叠", draftPrefs.codeFolding) { draftPrefs = draftPrefs.copy(codeFolding = it) }
            EditorBooleanToggleRow("软 Tab（空格缩进）", draftPrefs.softTab) { draftPrefs = draftPrefs.copy(softTab = it) }
            EditorBooleanToggleRow("自动缩进", draftPrefs.autoIndent) { draftPrefs = draftPrefs.copy(autoIndent = it) }
            EditorBooleanToggleRow("自动闭合括号/引号", draftPrefs.autoCloseBrackets) { draftPrefs = draftPrefs.copy(autoCloseBrackets = it) }
            EditorBooleanToggleRow("HTML 标签闭合与同步重命名", draftPrefs.autoCloseTags) { draftPrefs = draftPrefs.copy(autoCloseTags = it) }
            EditorBooleanToggleRow("彩虹括号", draftPrefs.rainbowBrackets) { draftPrefs = draftPrefs.copy(rainbowBrackets = it) }
            EditorBooleanToggleRow("本地词汇补全", draftPrefs.wordCompletion) { draftPrefs = draftPrefs.copy(wordCompletion = it) }
        }
        Spacer(modifier = Modifier.height(14.dp))
        WorkspaceDialogActions(
            confirmLabel = "保存",
            onCancel = requestDismiss,
            onConfirm = {
                onUpdate(draftPrefs)
                requestDismiss()
            },
        )
    }
}

@Composable
private fun EditorOptionStepperRow(
    label: String,
    valueText: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val decInteraction = remember { MutableInteractionSource() }
    val incInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 13.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable(decInteraction, null, enabled = canDecrease, onClick = onDecrease),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "−",
                    style = TextStyle(
                        color = if (canDecrease) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
            Text(
                text = valueText,
                modifier = Modifier.widthIn(min = 48.dp),
                textAlign = TextAlign.Center,
                style = TextStyle(
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable(incInteraction, null, enabled = canIncrease, onClick = onIncrease),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = if (canIncrease) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun <T> EditorSegmentedChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 13.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, text) ->
                val isSelected = value == selected
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                        .border(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape,
                        )
                        .clickable(interaction, null) { onSelect(value) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = text,
                        style = TextStyle(
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorBooleanToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clickable(interaction, null) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 13.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(24.dp)
                .clip(CircleShape)
                .background(if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                .border(
                    1.dp,
                    if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape,
                )
                .padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant),
            )
        }
    }
}

private data class ConsoleLogEntry(
    val level: String,
    val message: String,
)

internal val previewPress = PressHighlight(EditorColors.TextPrimary)

@Composable
internal fun PreviewActions(onClose: () -> Unit, beforeCancel: @Composable RowScope.() -> Unit = {}) {
    HorizontalDivider(thickness = 1.dp, color = EditorColors.SurfaceBorder.copy(alpha = 0.72f))
    CompositionLocalProvider(LocalIndication provides previewPress) {
        Row(Modifier.fillMaxWidth().height(40.dp).background(EditorColors.SurfaceContainer)) {
            beforeCancel()
            PreviewKey("取消", onClick = onClose)
        }
    }
}

@Composable
private fun PreviewDivider() {
    Spacer(Modifier.width(1.dp).fillMaxHeight().background(EditorColors.SurfaceBorder.copy(alpha = 0.72f)))
}

@Composable
private fun RowScope.PreviewKey(label: String, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (active) EditorColors.AccentBlue else EditorColors.TextPrimary,
            fontFamily = EditorColors.UiFontFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private const val previewPageUrl = "https://preview.termux.local/"

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebPreviewOverlay(
    fileName: String,
    dirty: Boolean,
    previewKind: EditorPreviewKind,
    content: String,
    onClose: () -> Unit,
) {
    var refreshSeed by remember { mutableIntStateOf(0) }
    val consoleLogs = remember { mutableStateListOf<ConsoleLogEntry>() }
    var showConsole by remember(previewKind) {
        mutableStateOf(previewKind == EditorPreviewKind.JavaScript)
    }

    BackHandler(enabled = true) { onClose() }

    val script = previewKind == EditorPreviewKind.JavaScript
    Column(
        Modifier.fillMaxSize().background(EditorColors.SurfaceContainer)
            .statusBarsPadding().navigationBarsPadding(),
    ) {
        EditorTopHeader(fileName, 0, 0, 0, dirty, if (script) "JavaScript" else "HTML")
        val coroutineScope = rememberCoroutineScope()

        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                val page = WebPreviewSource(previewKind, content)
                WebView(ctx).apply {
                    layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                    setBackgroundColor(EditorColors.Background.toArgb())
                    settings.blockNetworkLoads = true
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val host = request?.url?.host
                            return host != "preview.termux.local"
                        }

                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): WebResourceResponse? {
                            val uri = request?.url ?: return null
                            if (request.isForMainFrame && uri.toString() == previewPageUrl) {
                                return WebResourceResponse("text/html", "UTF-8", page.open())
                            }
                            if (uri.scheme == "data") return null
                            return WebResourceResponse(
                                "text/plain",
                                "UTF-8",
                                403,
                                "Blocked",
                                emptyMap(),
                                ByteArrayInputStream(ByteArray(0)),
                            )
                        }
                    }
                    webChromeClient = WebChromeClient()
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun postLog(level: String, message: String) {
                                coroutineScope.launch(Dispatchers.Main) {
                                    if (consoleLogs.size >= 200) consoleLogs.removeAt(0)
                                    consoleLogs.add(ConsoleLogEntry(level, message))
                                }
                            }
                        },
                        "TermuxXConsole",
                    )
                }
            },
            onReset = null,
            onRelease = { it.destroy() },
            update = { view ->
                if (view.tag != refreshSeed) {
                    view.tag = refreshSeed
                    view.loadUrl(previewPageUrl)
                }
            },
        )

        AnimatedVisibility(visible = showConsole) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .background(EditorColors.SurfaceContainer)
                    .border(1.dp, EditorColors.SurfaceBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "控制台",
                        style = TextStyle(
                            color = EditorColors.AccentBlue,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                    Text(
                        text = "清空",
                        modifier = Modifier.clickable(enabled = consoleLogs.isNotEmpty(), role = Role.Button) { consoleLogs.clear() }.padding(6.dp),
                        style = TextStyle(
                            color = EditorColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(EditorColors.SurfaceContainer),
                )
                if (consoleLogs.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "暂无输出",
                            style = TextStyle(
                                color = EditorColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(consoleLogs) { entry ->
                            val levelColor = when (entry.level) {
                                "error" -> EditorColors.DangerAccent
                                "warn" -> previewHighlighter.palette.stringLiteral
                                else -> EditorColors.TextPrimary
                            }
                            Text(
                                text = "[${entry.level}] ${entry.message}",
                                style = TextStyle(
                                    color = levelColor,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }
        }
        PreviewActions(onClose) {
            PreviewKey(if (script) "运行" else "刷新") {
                consoleLogs.clear()
                refreshSeed++
            }
            PreviewDivider()
            PreviewKey("日志", active = showConsole) { showConsole = !showConsole }
            PreviewDivider()
        }
    }
}

@Composable
private fun SearchLensIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val r = size.minDimension * 0.30f
        val center = Offset(size.width * 0.44f, size.height * 0.44f)
        drawCircle(color, r, center, style = Stroke(stroke))
        drawLine(
            color,
            Offset(center.x + r * 0.72f, center.y + r * 0.72f),
            Offset(size.width * 0.86f, size.height * 0.86f),
            stroke,
            StrokeCap.Round,
        )
    }
}

@Composable
private fun PreviewPlayIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val p = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.18f)
            lineTo(size.width * 0.82f, size.height * 0.50f)
            lineTo(size.width * 0.28f, size.height * 0.82f)
            close()
        }
        drawPath(p, color, style = Stroke(stroke, join = StrokeJoin.Round))
    }
}

@Composable
private fun UndoRedoIcon(isUndo: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val headX = if (isUndo) size.width * 0.22f else size.width * 0.78f
        val dir = if (isUndo) 1f else -1f
        val arrow = Path().apply {
            moveTo(headX + dir * size.width * 0.18f, size.height * 0.20f)
            lineTo(headX, size.height * 0.38f)
            lineTo(headX + dir * size.width * 0.18f, size.height * 0.56f)
        }
        drawPath(arrow, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))

        val body = Path().apply {
            moveTo(headX, size.height * 0.38f)
            lineTo(size.width * 0.50f + dir * size.width * 0.16f, size.height * 0.38f)
            quadraticTo(
                size.width * 0.50f + dir * size.width * 0.36f,
                size.height * 0.38f,
                size.width * 0.50f + dir * size.width * 0.36f,
                size.height * 0.60f,
            )
            quadraticTo(
                size.width * 0.50f + dir * size.width * 0.36f,
                size.height * 0.80f,
                size.width * 0.50f + dir * size.width * 0.14f,
                size.height * 0.80f,
            )
            lineTo(size.width * 0.50f - dir * size.width * 0.16f, size.height * 0.80f)
        }
        drawPath(body, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SaveDiskIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.14f, size.height * 0.14f),
            size = Size(size.width * 0.72f, size.height * 0.72f),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
            style = Stroke(stroke),
        )
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.30f, size.height * 0.14f),
            size = Size(size.width * 0.36f, size.height * 0.24f),
            style = Stroke(stroke),
        )
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.28f, size.height * 0.54f),
            size = Size(size.width * 0.44f, size.height * 0.32f),
            style = Stroke(stroke),
        )
    }
}

@Composable
private fun ChevronUpDownIcon(isUp: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        val p = Path().apply {
            if (isUp) {
                moveTo(size.width * 0.20f, size.height * 0.64f)
                lineTo(size.width * 0.50f, size.height * 0.34f)
                lineTo(size.width * 0.80f, size.height * 0.64f)
            } else {
                moveTo(size.width * 0.20f, size.height * 0.36f)
                lineTo(size.width * 0.50f, size.height * 0.66f)
                lineTo(size.width * 0.80f, size.height * 0.36f)
            }
        }
        drawPath(p, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun CloseCrossIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = 1.6.dp.toPx()
        drawLine(color, Offset(size.width * 0.22f, size.height * 0.22f), Offset(size.width * 0.78f, size.height * 0.78f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.78f, size.height * 0.22f), Offset(size.width * 0.22f, size.height * 0.78f), stroke, StrokeCap.Round)
    }
}
