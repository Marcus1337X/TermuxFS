package com.termux.x.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.termux.x.ui.model.DirectoryPickerPurpose
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.visibleEntries
import com.termux.x.ui.model.FileRules
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.theme.LeafGreenDarkColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FileRenameDialog(
    node: FileNode,
    siblingNames: Set<String>,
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
        !node.isDirectory && !FileRules.hasValidFileExtension(trimmedInput) -> "名称必须带有后缀"
        node.type == FileEntryType.ProjectFolder && trimmedInput.contains('.') -> "名称不能带有后缀"
        else -> null
    }
    val immediateError = remember(rawInput, trimmedInput, node.name, siblingNames) {
        if (trimmedInput.isEmpty() || unchanged) {
            null
        } else {
            val baseErr = FileRules.validateSingleEntryName(rawInput)
            when {
                baseErr != null -> baseErr
                rawInput in siblingNames -> "名称已存在"
                else -> null
            }
        }
    }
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
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    width = 1.dp,
                    color = if (validationError != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        LeafGreenDarkColors.InputBorder
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (rawInput.isEmpty()) {
                Text(
                    text = when (node.type) {
                        FileEntryType.ProjectFolder -> "输入项目名称"
                        FileEntryType.Folder -> "输入目录名称"
                        FileEntryType.File -> "输入文件名称"
                    },
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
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
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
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
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        SheetDualActionButtons(
            confirmLabel = "确定",
            confirmEnabled = canConfirm,
            onCancel = requestDismiss,
            onConfirm = { submit() },
        )
    }
}

@Composable
fun FilePropertiesSheet(
    node: FileNode,
    absolutePath: String,
    onCopyPath: () -> Unit = {},
    onDismiss: () -> Unit,
) {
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

    val sizeDisplay = remember(node.id, node.knownChildCount, node.childrenUnlisted, node.sizeBytes, node.sizeText) {
        node.displaySize
    }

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
                    topColor = LeafGreenDarkColors.SheetTopHighlight,
                    bottomColor = UnifiedSheetTokens.Background,
                    elevation = 16.dp,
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
                        .background(LeafGreenDarkColors.SurfaceContainer.copy(alpha = 0.5f))
                        .border(1.dp, UnifiedSheetTokens.SubtleBorder, iconBoxShape),
                    contentAlignment = Alignment.Center,
                ) {
                    when (node.type) {
                        FileEntryType.Folder -> FileFolderIcon(LeafGreenDarkColors.AccentAmber, Modifier.size(24.dp))
                        FileEntryType.ProjectFolder -> ProjectFolderIcon(LeafGreenDarkColors.AccentPurple, Modifier.size(24.dp))
                        FileEntryType.File -> FileDocumentIcon(LeafGreenDarkColors.AccentCyan, Modifier.size(24.dp))
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = node.name,
                        style = TextStyle(
                            color = LeafGreenDarkColors.TextPrimary,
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
                            color = LeafGreenDarkColors.TextSecondary,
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
                PropertyKeyValueRow(if (node.isDirectory) "包含" else "大小", sizeDisplay)
                PropertyDivider()
                val modifiedTime = remember(node.modifiedAtMs, node.modifiedTime) { node.fullModifiedTime }
                PropertyKeyValueRow("修改时间", modifiedTime)
                PropertyDivider()
                PropertyKeyValueRow("权限", node.permissions)
                PropertyDivider()
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "路径",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(UnifiedSheetTokens.CardShape)
                        .background(UnifiedSheetTokens.InnerCardBg)
                        .border(1.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    SelectionContainer {
                        Text(
                            text = absolutePath,
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        val copyBtnShape = remember { RoundedCornerShape(9.dp) }
                        val copyInteraction = remember { MutableInteractionSource() }
                        val accent = if (showCopiedHint) {
                            LeafGreenDarkColors.AccentGreen
                        } else {
                            LeafGreenDarkColors.AccentBlue
                        }
                        Row(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(copyBtnShape)
                                .background(accent.copy(alpha = 0.14f))
                                .border(0.85.dp, accent.copy(alpha = 0.65f), copyBtnShape)
                                .clickable(copyInteraction, null) {
                                    clipboardManager.setText(AnnotatedString(absolutePath))
                                    pathCopiedVersion++
                                    onCopyPath()
                                }
                                .padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            OpCopyIcon(
                                color = accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = if (showCopiedHint) "已复制" else "复制",
                                style = TextStyle(
                                    color = accent,
                                    fontFamily = LeafGreenDarkColors.UiFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            SheetSingleActionButton(
                label = "关闭",
                onClick = { animateDismiss() },
            )
        }
    }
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
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        Text(
            text = value,
            style = TextStyle(
                color = LeafGreenDarkColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.5.sp,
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
            .background(LeafGreenDarkColors.SurfaceContainer),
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
        color = LeafGreenDarkColors.TextPrimary,
        fontWeight = FontWeight.Bold,
    )
    val mainPrompt = remember(selectedNodes) {
        buildAnnotatedString {
            if (isSingle) {
                append("确定删除「")
                withStyle(boldEmphasis) {
                    append(selectedNodes.first().name)
                }
                append("」？")
            } else {
                append("确定删除选中的 ")
                withStyle(boldEmphasis) {
                    append("${selectedNodes.size}")
                }
                append(" 项？")
            }
        }
    }
    val warningDesc = if (hasDirectory) {
        "目录及其内容也将被删除，无法恢复。"
    } else {
        "删除后无法恢复。"
    }

    AdaptiveBottomSheet(onDismiss = onDismiss) { requestDismiss ->
        SheetTitleHeader(title = title)

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = mainPrompt,
            style = TextStyle(
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = warningDesc,
            style = TextStyle(
                color = LeafGreenDarkColors.TextSecondary,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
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

        SheetDualActionButtons(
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
    onCreateFolderAt: suspend (targetSegments: List<String>, folderName: String) -> Unit,
    onConfirmTarget: (targetSegments: List<String>) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    onLockImeHidden: () -> Unit,
    onDismiss: () -> Unit,
) {
    val initialRoot = if (fromEditor) listOf("\u0000picker")
        else FileRules.toHomeSegments(initialSection, emptyList())
    var currentSegments by remember(initialRoot) { mutableStateOf(initialRoot) }
    val section = FileRules.sectionOf(currentSegments)
    val storageRoot = remember(section) { FileRules.toHomeSegments(section, emptyList()) }
    val editing = fromEditor && currentSegments == initialRoot
    val inSubDirectory = !editing && currentSegments != storageRoot
    val parentSegments = when {
        inSubDirectory -> currentSegments.dropLast(1)
        currentSegments != initialRoot -> initialRoot
        else -> null
    }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var isExecuting by remember { mutableStateOf(false) }
    var localToast by remember { mutableStateOf<String?>(null) }
    var localToastVersion by remember { mutableIntStateOf(0) }

    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val unifiedHeight = rememberUnifiedSheetHeight()
    val dismissThresholdPx = with(density) { 88.dp.toPx() }
    var sheetHeightPx by remember {
        mutableIntStateOf(with(density) { unifiedHeight.toPx().toInt() })
    }
    val offsetY = remember { Animatable(with(density) { unifiedHeight.toPx() }) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(localToastVersion) {
        if (localToastVersion > 0 && localToast != null) {
            delay(1500L)
            localToast = null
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

    var listing by remember(currentSegments, filesRevision) { mutableStateOf<Result<List<FileNode>>?>(null) }
    LaunchedEffect(currentSegments, filesRevision) {
        listing = try {
            Result.success(if (editing) emptyList() else loadDirectory(currentSegments))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    val isLoadingCurrent = listing == null
    val allEntriesInCurrent = listing?.getOrNull().orEmpty()
    val loadError = listing?.exceptionOrNull()?.let { it.message ?: "无法读取目录" }

    val subDirectories = remember(allEntriesInCurrent, currentSegments) {
        visibleEntries(currentSegments, allEntriesInCurrent).filter { it.isDirectory }
    }
    val displayPath = remember(currentSegments) {
        if (editing) "/editor-storage" else FileRules.toDisplayPath(currentSegments)
    }
    val pinnedLocations = FileRules.pinnedLocations(
        initialSection, fromEditor, systemRoot, atStart = currentSegments == initialRoot,
    )

    val validationError = loadError ?: remember(
        purpose,
        outputName,
        allEntriesInCurrent,
        sourceParentSegments,
        sourceNodes,
        currentSegments,
    ) {
        FileRules.validateTransferTargetEntries(
            purpose = purpose,
            targetEntries = allEntriesInCurrent,
            sourceParentSegments = sourceParentSegments,
            sourceNodes = sourceNodes,
            targetSegments = currentSegments,
            outputName = outputName,
        )
    }
    val canConfirm = !editing && validationError == null && !isExecuting && !isLoadingCurrent

    val actionHeaderRight = when (purpose) {
        DirectoryPickerPurpose.Compress -> "保存压缩包"
        DirectoryPickerPurpose.Extract -> "解压到指定目录"
        DirectoryPickerPurpose.Copy -> "复制 ${sourceNodes.size} 项"
        DirectoryPickerPurpose.Move -> "移动 ${sourceNodes.size} 项"
    }
    val confirmButtonText = when {
        purpose == DirectoryPickerPurpose.Compress -> "确认压缩"
        purpose == DirectoryPickerPurpose.Extract -> "确认解压"
        isExecuting && purpose == DirectoryPickerPurpose.Copy -> "复制中…"
        isExecuting && purpose == DirectoryPickerPurpose.Move -> "移动中…"
        purpose == DirectoryPickerPurpose.Copy -> "确认粘贴"
        else -> "确认移动"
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
                .height(unifiedHeight)
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .tactileSurface(
                    shape = UnifiedSheetTokens.SheetShape,
                    topColor = LeafGreenDarkColors.SheetTopHighlight,
                    bottomColor = UnifiedSheetTokens.Background,
                    elevation = 16.dp,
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
            Column(modifier = Modifier.fillMaxSize()) {
                UnifiedSheetDragHandle()
                Spacer(modifier = Modifier.height(8.dp))

                SheetTitleHeader(
                    title = "目录",
                    trailingText = actionHeaderRight,
                )

                Spacer(modifier = Modifier.height(10.dp))

                FilePathBar(
                    section = section,
                    displayPath = displayPath,
                    canNavigateUp = parentSegments != null,
                    inElevatedSurface = true,
                    onClick = {
                        if (!isExecuting && parentSegments != null) currentSegments = parentSegments
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (pinnedLocations.isEmpty() && subDirectories.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "无下级目录",
                            style = TextStyle(
                                color = LeafGreenDarkColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        items(pinnedLocations, key = { "storage-root-${it.name}" }) { location ->
                            val accent = when (location) {
                                FileToolSection.Directory -> LeafGreenDarkColors.AccentAmber
                                FileToolSection.Project -> LeafGreenDarkColors.AccentPurple
                                FileToolSection.SystemStorage -> LeafGreenDarkColors.AccentBlue
                            }
                            val label = if (location == FileToolSection.Project) "项目存储" else location.title
                            val pinnedInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(UnifiedSheetTokens.CardShape)
                                    .background(LeafGreenDarkColors.SurfaceTopHighlight.copy(alpha = 0.72f))
                                    .border(
                                        width = 1.dp,
                                        color = accent.copy(alpha = 0.55f),
                                        shape = UnifiedSheetTokens.CardShape,
                                    )
                                    .clickable(pinnedInteraction, null, enabled = !isExecuting) {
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
                                SquircleIconBadge(
                                    tintColor = accent,
                                    size = 34.dp,
                                    cornerRadius = 10.dp,
                                ) {
                                    when (location) {
                                        FileToolSection.Project -> ProjectFolderIcon(accent, Modifier.size(20.dp))
                                        FileToolSection.Directory -> HomeHouseIcon(accent, Modifier.size(20.dp))
                                        FileToolSection.SystemStorage -> SystemStorageIcon(accent, Modifier.size(20.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = label,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        color = LeafGreenDarkColors.TextPrimary,
                                        fontFamily = LeafGreenDarkColors.UiFontFamily,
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
                            items = subDirectories,
                            key = { it.id },
                        ) { dirNode ->
                            val rowInteraction = remember { MutableInteractionSource() }
                            val dirBadgeTint = if (dirNode.type == FileEntryType.ProjectFolder) {
                                LeafGreenDarkColors.AccentPurple
                            } else {
                                LeafGreenDarkColors.AccentAmber
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .clip(UnifiedSheetTokens.CardShape)
                                    .background(LeafGreenDarkColors.SurfaceTopHighlight.copy(alpha = 0.55f))
                                    .border(0.85.dp, UnifiedSheetTokens.SubtleBorder, UnifiedSheetTokens.CardShape)
                                    .clickable(rowInteraction, null, enabled = !isExecuting) {
                                        currentSegments = currentSegments + dirNode.name
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SquircleIconBadge(
                                    tintColor = dirBadgeTint,
                                    size = 34.dp,
                                    cornerRadius = 10.dp,
                                ) {
                                    if (dirNode.type == FileEntryType.ProjectFolder) {
                                        ProjectFolderIcon(
                                            color = LeafGreenDarkColors.AccentPurple,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    } else {
                                        FileFolderIcon(
                                            color = LeafGreenDarkColors.AccentAmber,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = dirNode.name,
                                    modifier = Modifier.weight(1f),
                                    style = TextStyle(
                                        color = LeafGreenDarkColors.TextPrimary,
                                        fontFamily = LeafGreenDarkColors.UiFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                ChevronRightSmallIcon(
                                    color = LeafGreenDarkColors.TextMuted,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (validationError != null) {
                    Text(
                        text = validationError,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp),
                        color = UnifiedSheetTokens.DangerAccent,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                PickerActions(
                    canReturnRoot = !isExecuting && inSubDirectory,
                    canReturnUp = !isExecuting && parentSegments != null,
                    canCreate = !editing && !isExecuting && !isLoadingCurrent && loadError == null,
                    onRoot = { currentSegments = storageRoot },
                    onUp = { if (parentSegments != null) currentSegments = parentSegments },
                    onCreate = { showNewFolderDialog = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )

                Spacer(modifier = Modifier.height(10.dp))

                SheetDualActionButtons(
                    confirmLabel = confirmButtonText,
                    cancelEnabled = !isExecuting,
                    confirmEnabled = canConfirm,
                    onCancel = { animateDismiss() },
                    onConfirm = {
                        isExecuting = true
                        onConfirmTarget(currentSegments)
                    },
                )
            }

            AnimatedVisibility(
                visible = localToast != null,
                enter = fadeIn(tween(140)),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 108.dp),
            ) {
                FileActionToastPill(message = localToast.orEmpty())
            }
        }

        if (showNewFolderDialog) {
            PickerNewFolderDialog(
                isProjectRoot = FileRules.isProjectStorageRoot(currentSegments),
                existingNames = allEntriesInCurrent.map { it.name }.toSet(),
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
                            onCreateFolderAt(currentSegments, newFolderName)
                            currentSegments = currentSegments + newFolderName
                            localToast = "已新建目录"
                        } catch (e: Exception) {
                            localToast = e.message ?: "创建失败"
                        } finally {
                            isExecuting = false
                            localToastVersion++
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
    existingNames: Set<String>,
    onRequestShowImeWindowMode: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var nameText by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmed = nameText.trim()
    val hasSuffixViolation = isProjectRoot && trimmed.isNotEmpty() && trimmed.contains('.')
    val immediateError = remember(trimmed, existingNames) {
        if (trimmed.isEmpty()) {
            null
        } else {
            val baseErr = FileRules.validateSingleEntryName(trimmed)
            when {
                baseErr != null -> baseErr
                trimmed in existingNames -> "名称已存在"
                else -> null
            }
        }
    }
    val errorMsg = immediateError ?: if (attemptedSubmit && hasSuffixViolation) "名称不能带有后缀" else null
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
                .background(LeafGreenDarkColors.InputBackground)
                .border(
                    width = 1.dp,
                    color = if (errorMsg != null) {
                        UnifiedSheetTokens.DangerAccent.copy(alpha = 0.85f)
                    } else {
                        LeafGreenDarkColors.InputBorder
                    },
                    shape = UnifiedSheetTokens.InputShape,
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (nameText.isEmpty()) {
                Text(
                    text = if (isProjectRoot) "输入项目名称" else "输入目录名称",
                    style = TextStyle(
                        color = LeafGreenDarkColors.TextSecondary,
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
                    color = LeafGreenDarkColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 15.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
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
                    fontSize = 11.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        SheetDualActionButtons(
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
    val bgColor = if (isError) UnifiedSheetTokens.DangerFill else LeafGreenDarkColors.SurfaceContainer
    val borderColor = if (isError) UnifiedSheetTokens.DangerBorder else UnifiedSheetTokens.SubtleBorder
    val iconColor = if (isError) UnifiedSheetTokens.DangerAccent else LeafGreenDarkColors.AccentGreen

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
                color = if (isError) UnifiedSheetTokens.DangerAccent else LeafGreenDarkColors.TextPrimary,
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
    inProjectRoot: Boolean,
    existingNames: Set<String>,
    onCurrent: (String) -> Unit,
    onChooseDirectory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val extract = FileRules.shouldExtract(nodes)
    var name by remember { mutableStateOf(FileRules.defaultArchiveName(nodes)) }
    val base = name.trim()
    val output = if (extract || base.endsWith(".zip", true)) base else "$base.zip"
    val error = FileRules.validateSingleEntryName(base)
    val currentError = when {
        inProjectRoot -> "请指定项目内或其他存储中的目录"
        output in existingNames -> "当前目录存在同名项"
        else -> null
    }
    val keyboard = LocalSoftwareKeyboardController.current
    AdaptiveBottomSheet(onDismiss = onDismiss, onBeforeDismiss = { keyboard?.hide() }) { close ->
        SheetTitleHeader(
            title = if (extract) "解压" else "压缩",
            trailingText = if (extract) nodes.single().name else "已选 ${nodes.size} 项",
        )
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(LeafGreenDarkColors.InputBackground)
                .border(1.dp, LeafGreenDarkColors.InputBorder, UnifiedSheetTokens.InputShape)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(color = LeafGreenDarkColors.TextPrimary, fontSize = 15.sp),
                cursorBrush = SolidColor(LeafGreenDarkColors.InputCursor),
            )
            if (!extract && !base.endsWith(".zip", true)) {
                Text(".zip", color = LeafGreenDarkColors.TextSecondary)
            }
        }
        (error ?: currentError)?.let {
            Text(it, Modifier.padding(top = 8.dp), color = UnifiedSheetTokens.DangerAccent, fontSize = 12.sp)
        }
        Spacer(Modifier.height(14.dp))
        SheetSingleActionButton(
            label = if (extract) "解压至当前目录" else "保存至当前目录",
            enabled = error == null && currentError == null,
            onClick = { keyboard?.hide(); onCurrent(output) },
        )
        Spacer(Modifier.height(10.dp))
        SheetSingleActionButton(
            label = if (extract) "解压至指定目录" else "保存至指定目录",
            enabled = error == null,
            onClick = { keyboard?.hide(); onChooseDirectory(output) },
        )
        Spacer(Modifier.height(10.dp))
        SheetSingleActionButton(label = "取消", isPrimary = false, onClick = close)
    }
}
