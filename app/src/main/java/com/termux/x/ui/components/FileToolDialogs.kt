package com.termux.x.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.util.UUID
import org.json.JSONArray
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.termux.x.Storage
import com.termux.x.ui.editor.CodeLanguageDetector
import com.termux.x.ui.model.DirectoryPickerPurpose
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.visibleEntries
import com.termux.x.editorDisplayPath
import com.termux.x.ui.model.EntryNames
import com.termux.x.ui.model.FileRules
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.theme.AppColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FileRenameDialog(
    node: FileNode,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initialSelection = remember(node.id, node.name, node.isDirectory) {
        if (!node.isDirectory) {
            val dotIndex = node.name.lastIndexOf('.')
            if (dotIndex > 0) TextRange(0, dotIndex) else TextRange(0, node.name.length)
        } else {
            TextRange(0, node.name.length)
        }
    }
    var fieldValue by remember(node.id) {
        mutableStateOf(TextFieldValue(text = node.name, selection = initialSelection))
    }
    var attemptedSubmit by remember(node.id) { mutableStateOf(false) }

    val rawInput = fieldValue.text
    val trimmedInput = rawInput.trim()
    val unchanged = rawInput == node.name
    val suffixViolationMsg = when {
        trimmedInput.isEmpty() || unchanged -> null
        !node.isDirectory && !FileRules.hasValidFileExtension(trimmedInput) -> "缺少文件后缀"
        node.type == FileEntryType.ProjectFolder && trimmedInput.contains('.') -> "名称不能含点号"
        else -> null
    }
    val immediateError = if (trimmedInput.isEmpty() || unchanged) null else FileRules.validateSingleEntryName(rawInput)
    val validationError = immediateError ?: if (attemptedSubmit) suffixViolationMsg else null
    val canConfirm = trimmedInput.isNotEmpty() && !unchanged && immediateError == null && !(attemptedSubmit && suffixViolationMsg != null)

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
        runCatching { focusRequester.requestFocus() }
        withFrameNanos { }
        keyboardController?.show()
        ViewCompat.getWindowInsetsController(view)?.show(WindowInsetsCompat.Type.ime())
    }

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun submit() {
        if (trimmedInput.isEmpty() || unchanged || immediateError != null) return
        if (suffixViolationMsg != null) {
            attemptedSubmit = true
            return
        }
        hideIme()
        onConfirm(rawInput)
    }

    AdaptiveBottomSheet(
        extraLift = UnifiedSheetTokens.DialogLift,
        onDismiss = onDismiss,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = "命名")

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(AppColors.Surface)
                .border(
                    width = 1.dp,
                    color = if (validationError != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        AppColors.Primary
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (rawInput.isEmpty()) {
                Text(
                    text = when (node.type) {
                        FileEntryType.ProjectFolder -> "项目名"
                        FileEntryType.Folder -> "目录名"
                        FileEntryType.File -> "文件名"
                    },
                    style = TextStyle(
                        color = AppColors.OnSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            BasicTextField(
                value = fieldValue,
                onValueChange = {
                    fieldValue = it
                    attemptedSubmit = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                singleLine = true,
                textStyle = TextStyle(
                    color = AppColors.OnSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                cursorBrush = SolidColor(AppColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        }

        if (validationError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = validationError,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        WorkspaceDialogActions(
            confirmLabel = "命名",
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
    }
}

@Composable
internal fun FilePropertiesSheet(
    node: FileNode,
    parent: List<String>,
    onDismiss: () -> Unit,
) {
    val absolutePath = if (parent.firstOrNull() == "\u0000")
        android.os.Environment.getExternalStorageDirectory().path + "/" + (parent.drop(1) + node.name).joinToString("/")
    else FileRules.REAL_HOME_PATH + "/" + (parent + node.name).joinToString("/")
    val clipboardManager = LocalClipboardManager.current
    var pathCopiedVersion by remember { mutableIntStateOf(0) }
    var showCopiedHint by remember { mutableStateOf(false) }

    LaunchedEffect(pathCopiedVersion) {
        if (pathCopiedVersion > 0) {
            showCopiedHint = true
            delay(1500L)
            showCopiedHint = false
        }
    }

    val unifiedHeight = rememberUnifiedSheetHeight()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember {
        mutableIntStateOf(with(density) { unifiedHeight.toPx().toInt() })
    }
    val offsetY = remember { Animatable(with(density) { unifiedHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(200))
    }

    fun animateDismiss() {
        if (isClosing) return
        isClosing = true
        coroutineScope.launch {
            offsetY.animateTo(sheetHeightPx.toFloat().coerceAtLeast(1f), tween(170))
            onDismiss()
        }
    }

    fun settleDrag(velocityY: Float) {
        if (offsetY.value > dismissThresholdPx || velocityY > 750f) {
            animateDismiss()
        } else {
            coroutineScope.launch {
                offsetY.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                )
            }
        }
    }

    BackHandler(enabled = !isClosing) { animateDismiss() }

    val nestedScroll = remember(dismissThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && offsetY.value > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val dragState = rememberDraggableState { delta ->
        coroutineScope.launch { offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f)) }
    }
    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }
    val iconBoxShape = remember { RoundedCornerShape(12.dp) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
                    .coerceIn(0f, 1f) * 0.60f
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(scrimInteraction, null, onClick = { animateDismiss() }),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(unifiedHeight)
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .tactileSurface(
                    shape = UnifiedSheetTokens.SheetShape,
                    bottomColor = UnifiedSheetTokens.Background,
                )
                .nestedScroll(nestedScroll)
                .draggable(dragState, Orientation.Vertical, onDragStopped = { settleDrag(it) })
                .clickable(sheetInteraction, null, onClick = {})
                .navigationBarsPadding()
                .padding(
                    start = UnifiedSheetTokens.HorizontalPadding,
                    end = UnifiedSheetTokens.HorizontalPadding,
                    top = 10.dp,
                    bottom = 16.dp,
                ),
        ) {
            UnifiedSheetDragHandle()
            Spacer(modifier = Modifier.height(8.dp))

            SheetTitleHeader(title = "属性")

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(iconBoxShape)
                        .background(AppColors.SurfaceContainer.copy(alpha = 0.5f))
                        .border(1.dp, UnifiedSheetTokens.SubtleBorder, iconBoxShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val media = node.mediaEntry(parent)
                    if (media != null) MediaArtwork(media, Modifier.fillMaxSize())
                    else EntryArtwork(node.type, 32.dp, node.name)
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = node.name,
                        style = TextStyle(
                            color = AppColors.OnSurface,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = node.shortTypeLabel,
                        style = TextStyle(
                            color = AppColors.OnSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                PropertyKeyValueRow("类型", node.typeLabel)
                PropertyDivider()
                if (!node.isDirectory) {
                    PropertyKeyValueRow("大小", node.displaySize)
                    PropertyDivider()
                }
                val modifiedTime = remember(node.modifiedAtMs, node.modifiedTime) { node.fullModifiedTime }
                PropertyKeyValueRow("修改时间", modifiedTime)
                PropertyDivider()
                PropertyKeyValueRow("权限", node.permissions)
                PropertyDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "路径",
                    style = TextStyle(
                        color = AppColors.OnSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Spacer(modifier = Modifier.height(8.dp))
                val pathStyle = TextStyle(
                    color = AppColors.OnSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                )
                val measurer = rememberTextMeasurer()
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val width = constraints.maxWidth
                    val pathLabel = remember(absolutePath, width, pathStyle, measurer) {
                        compactPropertyPath(absolutePath) { candidate ->
                            measurer.measure(candidate, pathStyle, softWrap = false).size.width <= width
                        }
                    }
                    SelectionContainer {
                        Text(text = pathLabel, style = pathStyle)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            WorkspaceDialogActions(
                cancelLabel = if (showCopiedHint) "已复制" else "复制路径",
                confirmLabel = "关闭",
                onCancel = {
                    clipboardManager.setText(AnnotatedString(absolutePath))
                    pathCopiedVersion++
                },
                onConfirm = { animateDismiss() },
            )
        }
    }
}

internal fun compactPropertyPath(path: String, fits: (String) -> Boolean): String {
    if (fits(path)) return path
    var start = path.lastIndexOf('/', path.lastIndexOf('/') - 1)
    if (start <= 0) return path
    while (true) {
        val previous = path.lastIndexOf('/', start - 1)
        if (previous <= 0 || !fits("…" + path.substring(previous))) break
        start = previous
    }
    return "…" + path.substring(start)
}

@Composable
private fun PropertyKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = AppColors.OnSurfaceVariant,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Text(
            text = value,
            style = TextStyle(
                color = AppColors.OnSurface,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
    }
}

@Composable
private fun PropertyDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(AppColors.SurfaceContainer),
    )
}

@Composable
fun FileDeleteConfirmDialog(
    selectedNodes: List<FileNode>,
    blockedReason: String?,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val isSingle = selectedNodes.size == 1
    val hasDirectory = selectedNodes.any { it.isDirectory }
    val title = when {
        !isSingle -> "删除所选项"
        selectedNodes.first().type == FileEntryType.ProjectFolder -> "删除项目"
        selectedNodes.first().isDirectory -> "删除目录"
        else -> "删除文件"
    }
    val boldEmphasis = SpanStyle(
        color = AppColors.OnSurface,
        fontWeight = if (isSingle) FontWeight.Bold else FontWeight.Medium,
    )
    val mainPrompt = remember(selectedNodes, boldEmphasis) {
        buildAnnotatedString {
            if (isSingle) {
                append("删除 ")
                withStyle(boldEmphasis) {
                    append(selectedNodes.first().name)
                }
                append("\u00A0？")
            } else {
                append("删除所选 ")
                withStyle(boldEmphasis) {
                    append("${selectedNodes.size}")
                }
                append(" 项？")
            }
        }
    }
    val warningDesc = if (hasDirectory) {
        "目录及其内容将永久删除。"
    } else {
        "删除后无法恢复。"
    }

    AdaptiveBottomSheet(onDismiss = onDismiss, extraLift = UnifiedSheetTokens.DialogLift) { requestDismiss ->
        SheetTitleHeader(title = title)

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = mainPrompt,
            style = TextStyle(
                color = AppColors.OnSurfaceVariant,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = warningDesc,
            style = TextStyle(
                color = AppColors.OnSurfaceVariant,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 12.5.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )

        if (blockedReason != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = blockedReason,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        WorkspaceDialogActions(
            confirmLabel = "删除",
            confirmEnabled = blockedReason == null,
            isDanger = true,
            onCancel = requestDismiss,
            onConfirm = onConfirmDelete,
        )
    }
}

@Composable
fun TargetDirectoryPickerSheet(
    purpose: DirectoryPickerPurpose,
    outputName: String?,
    filesRevision: Int,
    loadDirectory: suspend (List<String>) -> List<FileNode>,
    initialSection: FileToolSection,
    fromEditor: Boolean,
    systemRoot: Boolean,
    openSystemStorage: (onGranted: () -> Unit) -> Unit,
    sourceParentSegments: List<String>,
    sourceNodes: List<FileNode>,
    listHeightPx: Int,
    onCreateFolderAt: suspend (targetSegments: List<String>, folderName: String) -> String,
    onConfirmTarget: (targetSegments: List<String>) -> Unit,
    onAdd: suspend (Set<List<String>>, Boolean) -> Unit,
    isTypeScript: suspend (List<String>) -> Boolean,
    onRequestShowImeWindowMode: () -> Unit,
    onLockImeHidden: () -> Unit,
    onDismiss: () -> Unit,
) {
    val adding = purpose == DirectoryPickerPurpose.Add
    val start = if (adding) FileRules.addStart(initialSection) else initialSection
    val storageMenu = fromEditor || start == FileToolSection.Project
    val initialRoot = if (storageMenu) listOf("\u0000picker")
        else FileRules.toHomeSegments(start, emptyList())
    var currentSegments by rememberSaveable(initialRoot) { mutableStateOf(initialRoot) }
    val session = rememberSaveable { UUID.randomUUID().toString() }
    val cache = LocalContext.current.getSharedPreferences("pending-add", 0)
    var chosen by remember(session) {
        mutableStateOf<Set<List<String>>>(if (adding && cache.getString("session", null) == session) {
            cache.getStringSet("paths", null).orEmpty().mapTo(linkedSetOf()) { encoded ->
                val parts = JSONArray(encoded)
                List(parts.length()) { parts.getString(it) }
            }
        } else emptySet())
    }
    var removeOriginals by remember { mutableStateOf(false) }
    if (adding) {
        LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
            cache.edit().putString("session", session)
                .putStringSet("paths", chosen.mapTo(linkedSetOf()) { JSONArray(it).toString() }).apply()
        }
    }
    fun toggle(path: List<String>) {
        chosen = chosen.toMutableSet().apply { if (!add(path)) remove(path) }
    }
    val locationsOnly = storageMenu && currentSegments == initialRoot
    val section = if (locationsOnly) initialSection else FileRules.sectionOf(currentSegments)
    val storageRoot = remember(section) { FileRules.toHomeSegments(section, emptyList()) }
    val addingProject = adding && FileRules.isProjectStorageRoot(sourceParentSegments)
    val inSubDirectory = !locationsOnly && currentSegments != storageRoot
    val parentSegments = when {
        inSubDirectory -> currentSegments.dropLast(1)
        currentSegments != initialRoot -> initialRoot
        else -> null
    }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var isExecuting by remember { mutableStateOf(false) }
    var folderMessage by remember { mutableStateOf<String?>(null) }
    var folderMessageVersion by remember { mutableIntStateOf(0) }

    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val viewportHeight = with(density) { listHeightPx.toDp() }
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    val view = LocalView.current
    var sheetHeightPx by remember { mutableIntStateOf(view.height) }
    val offsetY = remember { Animatable(sheetHeightPx.toFloat()) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(folderMessageVersion) {
        if (folderMessageVersion > 0 && folderMessage != null) {
            delay(1500L)
            folderMessage = null
        }
    }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(200))
    }

    fun animateDismiss() {
        if (isClosing || isExecuting) return
        isClosing = true
        coroutineScope.launch {
            offsetY.animateTo(sheetHeightPx.toFloat().coerceAtLeast(1f), tween(170))
            if (adding) cache.edit().clear().apply()
            onDismiss()
        }
    }

    fun settleDrag(velocityY: Float) {
        if (isExecuting) return
        if (offsetY.value > dismissThresholdPx || velocityY > 750f) {
            animateDismiss()
        } else {
            coroutineScope.launch {
                offsetY.animateTo(
                    0f,
                    spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                )
            }
        }
    }

    BackHandler(enabled = !isClosing) {
        when {
            isExecuting -> Unit
            showNewFolderDialog -> {
                showNewFolderDialog = false
                onLockImeHidden()
            }
            parentSegments != null -> currentSegments = parentSegments
            else -> animateDismiss()
        }
    }

    val nestedScroll = remember(dismissThresholdPx, isExecuting) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!isExecuting && available.y < 0f && offsetY.value > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!isExecuting && available.y > 0f && source == NestedScrollSource.UserInput) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!isExecuting && offsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (!isExecuting) {
            coroutineScope.launch { offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f)) }
        }
    }

    var listing by remember(currentSegments, filesRevision, locationsOnly) { mutableStateOf<Result<List<FileNode>>?>(null) }
    LaunchedEffect(currentSegments, filesRevision, locationsOnly) {
        listing = try {
            Result.success(if (locationsOnly) emptyList() else loadDirectory(currentSegments))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    val isLoadingCurrent = listing == null
    val allEntriesInCurrent = listing?.getOrNull().orEmpty()
    val loadError = listing?.exceptionOrNull()?.let { it.message ?: "无法读取目录" }

    val foldersOnly = !adding || addingProject
    val targetPath = remember(fromEditor, sourceParentSegments) {
        if (fromEditor) editorDisplayPath else FileRules.toDisplayPath(sourceParentSegments)
    }
    val pickerEntries = remember(allEntriesInCurrent, currentSegments, foldersOnly) {
        val entries = visibleEntries(currentSegments, allEntriesInCurrent)
        if (foldersOnly) entries.filter { it.isDirectory } else entries.sortedByDescending { it.isDirectory }
    }
    val displayPath = when {
        !locationsOnly -> FileRules.toDisplayPath(currentSegments)
        fromEditor -> editorDisplayPath
        else -> "选择存储位置"
    }
    val pinnedLocations = FileRules.pinnedLocations(
        start, fromEditor, systemRoot, atStart = currentSegments == initialRoot,
    )

    val validationError = if (adding) {
        remember(chosen, sourceParentSegments, removeOriginals) {
            FileRules.additionError(chosen, sourceParentSegments, removeOriginals)
        }
    } else loadError ?: remember(
        purpose,
        sourceParentSegments,
        sourceNodes,
        currentSegments,
    ) {
        FileRules.validateTransferTargetEntries(
            purpose = purpose,
            sourceParentSegments = sourceParentSegments,
            sourceNodes = sourceNodes,
            targetSegments = currentSegments,
        )
    }
    val canConfirm = validationError == null && !isExecuting && !isClosing &&
        (if (adding) chosen.isNotEmpty() else !locationsOnly && !isLoadingCurrent)

    val archiveName = remember(outputName, allEntriesInCurrent, section, purpose) {
        outputName?.let {
            EntryNames(allEntriesInCurrent.map { node -> node.name }, section == FileToolSection.SystemStorage)
                .reserve(it, purpose == DirectoryPickerPurpose.Extract)
        }
    }
    val actionHeaderRight = when (purpose) {
        DirectoryPickerPurpose.Add -> "已选 ${chosen.size} 项"
        DirectoryPickerPurpose.Compress -> "保存压缩包"
        DirectoryPickerPurpose.Extract -> "解压至指定目录"
        DirectoryPickerPurpose.Copy -> "复制 ${sourceNodes.size} 项"
        DirectoryPickerPurpose.Move -> "移动 ${sourceNodes.size} 项"
    }
    val confirmButtonText = when {
        adding -> if (isExecuting) "添加中…" else "确认"
        purpose == DirectoryPickerPurpose.Compress -> "压缩至此"
        purpose == DirectoryPickerPurpose.Extract -> "解压至此"
        isExecuting && purpose == DirectoryPickerPurpose.Copy -> "复制中…"
        isExecuting && purpose == DirectoryPickerPurpose.Move -> "移动中…"
        purpose == DirectoryPickerPurpose.Copy -> "复制至此"
        else -> "移动至此"
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - (offsetY.value / sheetHeightPx.toFloat().coerceAtLeast(1f)))
                    .coerceIn(0f, 1f) * 0.60f
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(scrimInteraction, null, enabled = !isExecuting, onClick = { animateDismiss() }),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .tactileSurface(
                    shape = UnifiedSheetTokens.SheetShape,
                    bottomColor = UnifiedSheetTokens.Background,
                )
                .nestedScroll(nestedScroll)
                .draggable(dragState, Orientation.Vertical, onDragStopped = { settleDrag(it) })
                .clickable(sheetInteraction, null, onClick = {})
                .navigationBarsPadding()
                .padding(
                    start = UnifiedSheetTokens.HorizontalPadding,
                    end = UnifiedSheetTokens.HorizontalPadding,
                    top = 4.dp,
                    bottom = 8.dp,
                ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                UnifiedSheetDragHandle()
                Spacer(modifier = Modifier.height(4.dp))

                SheetTitleHeader(
                    title = if (adding) "添加" else "选择目录",
                    trailingText = if (canConfirm && archiveName != null) archiveName else actionHeaderRight,
                )

                Spacer(modifier = Modifier.height(10.dp))

                FilePathBar(
                    section = section,
                    displayPath = displayPath,
                    canNavigateUp = !isExecuting && parentSegments != null,
                    onClick = if (!isExecuting && parentSegments != null) {
                        { currentSegments = parentSegments }
                    } else null,
                )

                Spacer(modifier = Modifier.height(12.dp))

                val directoryList = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .height(viewportHeight)
                if (pinnedLocations.isEmpty() && pickerEntries.isEmpty()) {
                    Box(
                        modifier = directoryList,
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = when {
                                isLoadingCurrent || loadError != null -> ""
                                adding && !foldersOnly -> "空目录"
                                else -> "无下级目录"
                            },
                            style = TextStyle(
                                color = AppColors.OnSurfaceVariant,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = directoryList,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        items(pinnedLocations, key = { "storage-root-${it.name}" }) { location ->
                            val accent = when (location) {
                                FileToolSection.Directory -> AppColors.Primary
                                FileToolSection.Project -> AppColors.Tertiary
                                FileToolSection.SystemStorage -> AppColors.Primary
                            }
                            val label = if (location == FileToolSection.Project) "项目存储" else location.title
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(UnifiedSheetTokens.CardShape)
                                    .background(AppColors.SurfaceContainerHigh.copy(alpha = 0.72f))
                                    .border(
                                        width = 1.dp,
                                        color = accent.copy(alpha = 0.55f),
                                        shape = UnifiedSheetTokens.CardShape,
                                    )
                                    .graphicsLayer { alpha = if (isExecuting) 0.38f else 1f }
                                    .clickable(enabled = !isExecuting) {
                                        val destination = FileRules.toHomeSegments(location, emptyList())
                                        if (location == FileToolSection.SystemStorage) {
                                            openSystemStorage { currentSegments = destination }
                                        } else {
                                            currentSegments = destination
                                        }
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LeadingIcon(
                                    tintColor = accent,
                                    size = 38.dp,
                                ) {
                                    StorageArtwork(location, 30.dp)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = label,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        color = AppColors.OnSurface,
                                        fontFamily = AppColors.UiFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                ChevronRightSmallIcon(
                                    color = accent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                        items(
                            items = pickerEntries,
                            key = { "entry-${it.id}" },
                        ) { dirNode ->
                            val itemPath = currentSegments + dirNode.name
                            val selectable = adding && when {
                                fromEditor -> when {
                                    dirNode.isDirectory || dirNode.sizeBytes > Storage.TEXT_LIMIT -> false
                                    dirNode.name.endsWith(".ts", true) -> produceState(false, itemPath, dirNode.modifiedAtMs) {
                                        try {
                                            value = isTypeScript(itemPath)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            folderMessage = "无法读取 ${dirNode.name}"
                                            folderMessageVersion++
                                        }
                                    }.value
                                    else -> CodeLanguageDetector.isTextFile(dirNode.name)
                                }
                                initialSection == FileToolSection.Project -> dirNode.type != FileEntryType.ProjectFolder
                                else -> true
                            }
                            val actionable = dirNode.isDirectory || selectable
                            val checked = itemPath in chosen
                            val dirBadgeTint = if (dirNode.type == FileEntryType.ProjectFolder) {
                                AppColors.Tertiary
                            } else {
                                AppColors.Primary
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(UnifiedSheetTokens.CardShape)
                                    .background(AppColors.SurfaceContainerHigh.copy(alpha = 0.55f))
                                    .border(0.85.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
                                    .graphicsLayer { alpha = if (isExecuting) 0.38f else 1f }
                                    .clickable(enabled = !isExecuting && actionable) {
                                        if (dirNode.isDirectory) currentSegments = itemPath else toggle(itemPath)
                                    }
                                    .padding(start = 14.dp, end = if (selectable) 0.dp else 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LeadingIcon(
                                    tintColor = dirBadgeTint,
                                    size = 38.dp,
                                ) {
                                    EntryArtwork(dirNode.type, 30.dp, dirNode.name)
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = dirNode.name,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        color = AppColors.OnSurface,
                                        fontFamily = AppColors.UiFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (selectable) {
                                    Box(
                                        Modifier.size(54.dp).toggleable(
                                            value = checked, enabled = !isExecuting, role = Role.Checkbox,
                                            onValueChange = { toggle(itemPath) },
                                        ).semantics { contentDescription = dirNode.name },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        SelectionCircleIndicator(checked, AppColors.Primary, AppColors.OnSurfaceVariant, Modifier.size(22.dp))
                                    }
                                } else if (dirNode.isDirectory) {
                                    ChevronRightSmallIcon(AppColors.OnSurfaceVariant, Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val message = folderMessage
                when {
                    message != null -> DockHint(message)
                    adding && validationError != null -> DockHint(validationError, UnifiedSheetTokens.DangerAccent)
                    adding && loadError != null -> DockHint(loadError, UnifiedSheetTokens.DangerAccent)
                    adding && isLoadingCurrent -> DockHint("读取中…")
                    adding -> DockHint("添加至 $targetPath")
                    locationsOnly -> DockHint("请选择存储位置")
                    isLoadingCurrent -> DockHint("读取中…")
                    validationError != null -> DockHint(validationError, UnifiedSheetTokens.DangerAccent)
                    else -> DockHint("子目录 ${pickerEntries.size} 个")
                }

                PickerActions(
                    canReturnRoot = !isExecuting && inSubDirectory,
                    canReturnUp = !isExecuting && parentSegments != null,
                    canCreate = !locationsOnly && !isExecuting && !isLoadingCurrent && loadError == null,
                    onRoot = { currentSegments = storageRoot },
                    onUp = { if (parentSegments != null) currentSegments = parentSegments },
                    onCreate = { showNewFolderDialog = true },
                )

                Spacer(modifier = Modifier.height(10.dp))

                WorkspaceDialogActions(
                    confirmLabel = confirmButtonText,
                    cancelEnabled = !isExecuting,
                    confirmEnabled = canConfirm,
                    onCancel = { animateDismiss() },
                    onConfirm = {
                        if (isExecuting) return@WorkspaceDialogActions
                        isExecuting = true
                        if (!adding) {
                            onConfirmTarget(currentSegments)
                        } else {
                            val selected = chosen
                            val move = removeOriginals
                            coroutineScope.launch {
                                try {
                                    onAdd(selected, move)
                                    cache.edit().clear().apply()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    folderMessage = e.message ?: "添加失败"
                                    folderMessageVersion++
                                    isExecuting = false
                                }
                            }
                        }
                    },
                )
                if (adding) {
                    Text(
                        if (removeOriginals) "双击停用添加后删除原文件/目录" else "双击启用添加后删除原文件/目录",
                        color = UnifiedSheetTokens.DangerAccent,
                        fontSize = 12.sp,
                        fontWeight = if (removeOriginals) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                            .pointerInput(isExecuting) {
                                if (!isExecuting) detectTapGestures(onDoubleTap = { removeOriginals = !removeOriginals })
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }

        if (showNewFolderDialog) {
            PickerNewFolderDialog(
                isProjectRoot = FileRules.isProjectStorageRoot(currentSegments),
                onRequestShowImeWindowMode = onRequestShowImeWindowMode,
                onDismiss = {
                    showNewFolderDialog = false
                    onLockImeHidden()
                },
                onConfirm = { newFolderName ->
                    showNewFolderDialog = false
                    onLockImeHidden()
                    isExecuting = true
                    coroutineScope.launch {
                        try {
                            val createdName = onCreateFolderAt(currentSegments, newFolderName)
                            currentSegments = currentSegments + createdName
                            folderMessage = "已创建目录"
                        } catch (e: Exception) {
                            folderMessage = e.message ?: "创建失败"
                        } finally {
                            isExecuting = false
                            folderMessageVersion++
                        }
                    }

                },
            )
        }
    }
}

@Composable
private fun PickerNewFolderDialog(
    isProjectRoot: Boolean,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var nameText by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmed = nameText.trim()
    val hasSuffixViolation = isProjectRoot && trimmed.isNotEmpty() && trimmed.contains('.')
    val immediateError = if (trimmed.isEmpty()) null else FileRules.validateSingleEntryName(trimmed)
    val errorMsg = immediateError ?: if (attemptedSubmit && hasSuffixViolation) "名称不能含点号" else null
    val canConfirm = trimmed.isNotEmpty() && immediateError == null && !(attemptedSubmit && hasSuffixViolation)

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val view = LocalView.current

    LaunchedEffect(Unit) {
        onRequestShowImeWindowMode()
        runCatching { focusRequester.requestFocus() }
        withFrameNanos { }
        keyboardController?.show()
        ViewCompat.getWindowInsetsController(view)?.show(WindowInsetsCompat.Type.ime())
    }

    fun hideIme() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    fun submit() {
        if (trimmed.isEmpty() || immediateError != null) return
        if (hasSuffixViolation) {
            attemptedSubmit = true
            return
        }
        hideIme()
        onConfirm(trimmed)
    }

    AdaptiveBottomSheet(
        extraLift = UnifiedSheetTokens.DialogLift,
        onDismiss = onDismiss,
        handleBack = false,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = "新建")

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(AppColors.Surface)
                .border(
                    width = 1.dp,
                    color = if (errorMsg != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        AppColors.Primary
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (nameText.isEmpty()) {
                Text(
                    text = if (isProjectRoot) "项目名" else "目录名",
                    style = TextStyle(
                        color = AppColors.OnSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            BasicTextField(
                value = nameText,
                onValueChange = {
                    nameText = it
                    attemptedSubmit = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                singleLine = true,
                textStyle = TextStyle(
                    color = AppColors.OnSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                cursorBrush = SolidColor(AppColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        }

        if (errorMsg != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMsg,
                style = TextStyle(
                    color = UnifiedSheetTokens.DangerAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        WorkspaceDialogActions(
            confirmLabel = "创建",
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
    }
}

@Composable
fun FileActionToastPill(
    message: String,
    isError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val bgColor = if (isError) colors.errorContainer else colors.surfaceContainer
    val borderColor = if (isError) colors.error else colors.outlineVariant.copy(alpha = 0.72f)
    val iconColor = if (isError) colors.error else colors.primary

    Row(
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val strokePx = 1.4.dp.toPx()
            drawCircle(iconColor, radius = (size.minDimension - strokePx) * 0.5f, style = Stroke(strokePx))
            if (isError) {
                drawLine(
                    iconColor,
                    Offset(size.width * 0.5f, size.height * 0.28f),
                    Offset(size.width * 0.5f, size.height * 0.56f),
                    strokePx,
                    StrokeCap.Round,
                )
                drawCircle(
                    iconColor,
                    radius = strokePx * 0.65f,
                    center = Offset(size.width * 0.5f, size.height * 0.72f),
                )
            } else {
                val p = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.68f)
                    lineTo(size.width * 0.72f, size.height * 0.36f)
                }
                drawPath(p, iconColor, style = Stroke(strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Text(
            text = message,
            style = TextStyle(
                color = if (isError) colors.error else colors.onSurface,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}

@Composable
fun ArchiveDialog(
    nodes: List<FileNode>,
    extract: Boolean,
    requiresDirectoryChoice: Boolean,
    existingNames: Set<String>,
    shared: Boolean,
    onCurrent: (String) -> Unit,
    onChooseDirectory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(FileRules.defaultArchiveName(nodes)) }
    val base = if (extract) name else name.trim()
    val output = if (extract || base.endsWith(".zip", true)) base else "$base.zip"
    val error = FileRules.validateSingleEntryName(base)
    val currentError = if (requiresDirectoryChoice) "请选择其他目录" else null
    val keyboard = LocalSoftwareKeyboardController.current
    AdaptiveBottomSheet(
        onDismiss = onDismiss,
        extraLift = UnifiedSheetTokens.DialogLift,
        onBeforeDismiss = { keyboard?.hide() },
    ) { close ->
        SheetTitleHeader(
            title = if (extract) "解压" else "压缩",
            trailingText = if (extract) null else "已选 ${nodes.size} 项",
        )
        Spacer(Modifier.height(14.dp))
        if (extract) {
            Text(
                text = nodes.single().name,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
                color = AppColors.OnSurface,
                fontSize = 15.sp,
            )
        } else {
            Row(
                Modifier.fillMaxWidth().height(UnifiedSheetTokens.InputHeight)
                    .clip(UnifiedSheetTokens.InputShape)
                    .background(AppColors.Surface)
                    .border(1.dp, AppColors.Primary, UnifiedSheetTokens.InputShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = TextStyle(color = AppColors.OnSurface, fontSize = 15.sp),
                    cursorBrush = SolidColor(AppColors.Primary),
                )
                if (!base.endsWith(".zip", true)) {
                    Text(".zip", color = AppColors.OnSurfaceVariant)
                }
            }
            val currentName = remember(existingNames, output, shared) {
                EntryNames(existingNames, shared).reserve(output, false)
            }
            if (error == null && currentError == null && currentName != output) {
                Text(currentName, Modifier.padding(top = 8.dp), color = AppColors.OnSurfaceVariant, fontSize = 12.sp)
            }
        }
        (error ?: currentError)?.let {
            Text(it, Modifier.padding(top = 8.dp), color = UnifiedSheetTokens.DangerAccent, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        SheetSingleActionButton(
            label = "指定目录",
            enabled = error == null,
            onClick = { keyboard?.hide(); onChooseDirectory(output) },
        )
        Spacer(Modifier.height(10.dp))
        WorkspaceDialogActions(
            confirmLabel = "当前目录",
            confirmEnabled = error == null && currentError == null,
            onCancel = close,
            onConfirm = { keyboard?.hide(); onCurrent(output) },
        )
    }
}
