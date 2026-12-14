package com.termux.x.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.termux.x.ui.model.EntrySortOrder
import com.termux.x.ui.model.FileActionAvailability
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileNode
import com.termux.x.ui.model.FileOperation
import com.termux.x.ui.model.FileSearchExcludeMode
import com.termux.x.ui.model.FileSearchHit
import com.termux.x.ui.model.FileSearchScope
import com.termux.x.ui.model.FileRules
import com.termux.x.ui.model.FileToolSection
import com.termux.x.ui.model.FileTypeFilter
import com.termux.x.ui.model.FileViewMode
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.AppColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val FileCardSurfaceIdle get() = AppColors.SurfaceContainer.copy(alpha = 0.50f)
private val FileActionDisabledBg get() = AppColors.SurfaceContainer.copy(alpha = 0.24f)
private val FileActionDisabledColor get() = AppColors.OnSurfaceVariant.copy(alpha = 0.36f)
private val FileSelectionUncheckedDot get() = AppColors.OnSurfaceVariant.copy(alpha = 0.50f)
private val FileDeleteAccent get() = AppColors.Error

@Composable
fun FileToolScreen(
    section: FileToolSection,
    filesRevision: Int,
    directoryEntries: List<FileNode>,
    directoryLoading: Boolean,
    directoryError: String?,
    onSearchFiles: suspend (
        currentHomeSegments: List<String>,
        section: FileToolSection,
        query: String,
        scope: FileSearchScope,
        excludeMode: FileSearchExcludeMode,
        typeFilter: FileTypeFilter,
    ) -> List<FileSearchHit>,
    sectionPath: List<String>,
    sortOrder: EntrySortOrder,
    typeFilter: FileTypeFilter,
    selectedIds: Set<String>,
    onStorageSwitch: () -> Unit,
    onSectionPathChange: (List<String>) -> Unit,
    onNavigateToHomeDirectory: (targetHomeSegments: List<String>) -> Unit,
    onRequestShowImeWindowMode: () -> Unit,
    onSortOrderChange: (EntrySortOrder) -> Unit,
    onTypeFilterChange: (FileTypeFilter) -> Unit,
    onSelectedIdsChange: (Set<String>) -> Unit,
    onSelectSubTool: (ToolsSubTool) -> Unit,
    onOpenFile: (parentHomeSegments: List<String>, node: FileNode) -> Unit,
    onRequestCreateEntry: (isProjectRootOnly: Boolean) -> Unit,
    onFileOperation: (operation: FileOperation, parentHomeSegments: List<String>, selectedNodes: List<FileNode>) -> Unit,
    statusBarTopPadding: Dp,
    modifier: Modifier = Modifier,
) {
    var viewMode by remember { mutableStateOf(FileViewMode.List) }
    var searchQuery by remember(section) { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var searchExcludeMode by remember { mutableStateOf(FileSearchExcludeMode.None) }
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun resetSearchState() {
        searchQuery = ""
        isSearchFocused = false
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    val isSearching = searchQuery.isNotBlank()

    val effectiveSearchScope = if (sectionPath.isEmpty()) {
        FileSearchScope.Global
    } else {
        FileSearchScope.InDirectory
    }
    val currentHomeSegments = remember(section, sectionPath) {
        FileRules.toHomeSegments(section, sectionPath)
    }
    val currentEntries = remember(directoryEntries, sortOrder, typeFilter) {
        val filtered = if (typeFilter == FileTypeFilter.All) directoryEntries else directoryEntries.filter(typeFilter::matches)
        FileRules.sortNodes(filtered, sortOrder)
    }
    val searchInputs = arrayOf(
        filesRevision, currentHomeSegments, section, searchQuery, effectiveSearchScope, searchExcludeMode, typeFilter,
    )
    var foundItems by remember(*searchInputs) { mutableStateOf<List<FileSearchHit>?>(null) }
    var fileIndexError by remember(*searchInputs) { mutableStateOf<String?>(null) }
    LaunchedEffect(*searchInputs) {
        if (!isSearching) return@LaunchedEffect
        delay(90L)
        try {
            foundItems = onSearchFiles(
                currentHomeSegments,
                section,
                searchQuery,
                effectiveSearchScope,
                searchExcludeMode,
                typeFilter,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            fileIndexError = error.message ?: "无法读取文件索引"
            foundItems = emptyList()
        }
    }
    val searchHits = foundItems.orEmpty()
    val loading = if (isSearching) foundItems == null && fileIndexError == null else directoryLoading
    val displayedEntries = remember(isSearching, searchHits, currentEntries) {
        if (isSearching) searchHits.map { it.node } else currentEntries
    }
    val searchHitById = remember(searchHits) {
        searchHits.associateBy { it.node.id }
    }
    val parentPathById = remember(searchHits) {
        searchHits.associate { it.node.id to it.displayParentPath }
    }

    val selectedNodes = remember(displayedEntries, selectedIds) {
        if (selectedIds.isEmpty()) emptyList() else displayedEntries.filter { it.id in selectedIds }
    }
    val isSelectionMode = selectedNodes.isNotEmpty()
    val isProjectRoot = FileRules.isProjectStorageRoot(currentHomeSegments)
    val effectiveActionParentSegments = remember(isSearching, selectedNodes, searchHitById, currentHomeSegments) {
        if (!isSearching) {
            currentHomeSegments
        } else {
            val parents = selectedNodes.mapNotNull { searchHitById[it.id]?.parentHomeSegments }.distinct()
            if (parents.size == 1) parents.first() else null
        }
    }
    val availability = remember(selectedNodes, effectiveActionParentSegments) {
        if (effectiveActionParentSegments != null) {
            FileRules.computeActionAvailability(selectedNodes, effectiveActionParentSegments)
        } else {
            FileActionAvailability()
        }
    }

    val displayPath = remember(currentHomeSegments) {
        FileRules.toDisplayPath(currentHomeSegments)
    }

    fun navigateToRoot() {
        resetSearchState()
        if (sectionPath.isNotEmpty()) onSectionPathChange(emptyList())
    }

    fun navigateUp() {
        resetSearchState()
        if (sectionPath.isNotEmpty()) onSectionPathChange(sectionPath.dropLast(1))
    }

    fun enterDirectory(name: String) = onSectionPathChange(sectionPath + name)

    fun toggleSelectItem(id: String) {
        val next = if (id in selectedIds) selectedIds - id else selectedIds + id
        onSelectedIdsChange(next)
    }

    fun handleItemClick(node: FileNode) {
        if (isSelectionMode) {
            toggleSelectItem(node.id)
        } else if (isSearching) {
            val hit = searchHitById[node.id] ?: return
            if (node.isDirectory) {
                resetSearchState()
                onSelectedIdsChange(emptySet())
                onNavigateToHomeDirectory(hit.parentHomeSegments + node.name)
            } else {
                onOpenFile(hit.parentHomeSegments, node)
            }
        } else if (node.isDirectory) {
            enterDirectory(node.name)
        } else {
            onOpenFile(currentHomeSegments, node)
        }
    }

    BackHandler(enabled = isSelectionMode || isSearching || isSearchFocused || sectionPath.isNotEmpty()) {
        when {
            isSelectionMode -> onSelectedIdsChange(emptySet())
            isSearching || isSearchFocused -> resetSearchState()
            sectionPath.isNotEmpty() -> navigateUp()
        }
    }

    val rootBlankInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Surface)
            .clickable(
                interactionSource = rootBlankInteraction,
                indication = null,
                enabled = isSelectionMode || isSearching || isSearchFocused,
                onClick = {
                    if (isSelectionMode) {
                        onSelectedIdsChange(emptySet())
                    } else {
                        resetSearchState()
                    }
                },
            )
            .padding(top = statusBarTopPadding + 8.dp),
    ) {

        FileToolTopHeader(
            sectionTitle = if (section == FileToolSection.Project) "项目" else "文件",
            viewMode = viewMode,
            sortOrder = sortOrder,
            typeFilter = typeFilter,
            onToggleViewMode = {
                viewMode = if (viewMode == FileViewMode.List) {
                    FileViewMode.Grid
                } else {
                    FileViewMode.List
                }
            },
            onSelectSortOrder = onSortOrderChange,
            onSelectTypeFilter = onTypeFilterChange,
        )

        Spacer(modifier = Modifier.height(2.dp))

        FilePathBar(
            section = section,
            displayPath = displayPath,
            canNavigateUp = sectionPath.isNotEmpty(),
            onClick = {
                if (isSelectionMode) {
                    onSelectedIdsChange(emptySet())
                } else if (sectionPath.isNotEmpty()) {
                    navigateUp()
                }
            },
            modifier = Modifier.padding(horizontal = 14.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        val searchFocus = remember { FocusRequester() }
        val searchBarConsumeInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(54.dp)
                .recessedWell(shape = CircleShape)
                .clickable(searchBarConsumeInteraction, null, onClick = { searchFocus.requestFocus() })
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NotesSearchIcon(AppColors.OnSurfaceVariant, Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = if (isProjectRoot) "搜索项目" else "搜索文件或目录",
                        style = TextStyle(
                            color = AppColors.OnSurfaceVariant,
                            fontFamily = AppColors.UiFontFamily,
                            fontSize = 14.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSelectedIdsChange(emptySet())
                    },
                    modifier = Modifier.focusRequester(searchFocus)
                        .fillMaxWidth()
                        .onFocusChanged {
                            isSearchFocused = it.isFocused
                            if (it.isFocused) onRequestShowImeWindowMode()
                        },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = AppColors.OnSurface,
                        fontFamily = AppColors.UiFontFamily,
                        fontSize = 14.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    cursorBrush = SolidColor(AppColors.Primary),
                )
            }
            if (searchQuery.isNotEmpty()) {
                val clearInteraction = remember { MutableInteractionSource() }
                Text(
                    text = "清空",
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clickable(clearInteraction, null) {
                            searchQuery = ""
                            onSelectedIdsChange(emptySet())
                        },
                    style = TextStyle(
                        color = AppColors.Primary,
                        fontFamily = AppColors.UiFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            val excludeInteraction = remember { MutableInteractionSource() }
            val excludeAccent = when (searchExcludeMode) {
                FileSearchExcludeMode.None -> AppColors.OnSurfaceVariant
                FileSearchExcludeMode.ExcludeDirectories -> AppColors.Primary
                FileSearchExcludeMode.ExcludeFiles -> AppColors.Primary
            }
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (searchExcludeMode == FileSearchExcludeMode.None) {
                            AppColors.SurfaceContainer.copy(alpha = 0.55f)
                        } else {
                            excludeAccent.copy(alpha = 0.16f)
                        },
                    )
                    .clickable(excludeInteraction, null) {
                        searchExcludeMode = searchExcludeMode.next()
                        onSelectedIdsChange(emptySet())
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = searchExcludeMode.label,
                    style = TextStyle(
                        color = excludeAccent,
                        fontFamily = AppColors.UiFontFamily,
                        fontSize = 12.sp,
                        fontWeight = if (searchExcludeMode == FileSearchExcludeMode.None) FontWeight.Medium else FontWeight.SemiBold,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val blankAreaInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = blankAreaInteraction,
                    indication = null,
                    enabled = isSelectionMode || isSearching || isSearchFocused,
                    onClick = {
                        if (isSelectionMode) {
                            onSelectedIdsChange(emptySet())
                        } else {
                            resetSearchState()
                        }
                    },
                ),
        ) {
            if (displayedEntries.isEmpty() && !loading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val searchError = fileIndexError
                        val emptyText = when {
                            isSearching && searchError != null -> searchError
                            !isSearching && directoryError != null -> directoryError
                            isSearching && typeFilter != FileTypeFilter.All ->
                                "未找到「${typeFilter.label}」文件"
                            isSearching ->
                                "未找到匹配项"
                            typeFilter != FileTypeFilter.All ->
                                "暂无「${typeFilter.label}」文件"
                            else ->
                                if (isProjectRoot) "暂无项目" else "空目录"
                        }
                        Text(
                            text = emptyText,
                            style = TextStyle(
                                color = AppColors.OnSurfaceVariant,
                                fontFamily = AppColors.UiFontFamily,
                                fontSize = 14.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                        if (typeFilter != FileTypeFilter.All) {
                            val resetInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AppColors.Primary.copy(alpha = 0.14f))
                                    .border(
                                        0.85.dp,
                                        AppColors.Primary.copy(alpha = 0.55f),
                                        CircleShape,
                                    )
                                    .clickable(resetInteraction, null) {
                                        onTypeFilterChange(FileTypeFilter.All)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "显示全部",
                                    style = TextStyle(
                                        color = AppColors.Primary,
                                        fontFamily = AppColors.UiFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                )
                            }
                        }
                    }
                }
            } else if (viewMode == FileViewMode.List) {
                FileListContent(
                    entries = displayedEntries,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    bottomPadding = if (isSelectionMode) 14.dp else DockListPadding,
                    highlightQuery = searchQuery,
                    parentPathById = parentPathById,
                    onProperties = { node ->
                        val parent = searchHitById[node.id]?.parentHomeSegments ?: currentHomeSegments
                        onFileOperation(FileOperation.Properties, parent, listOf(node))
                    },
                    onItemClick = { node -> handleItemClick(node) },
                    onItemLongClick = { node ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!isSelectionMode) {
                            onSelectedIdsChange(setOf(node.id))
                        } else {
                            toggleSelectItem(node.id)
                        }
                    },
                )
            } else {
                FileGridContent(
                    entries = displayedEntries,
                    isSelectionMode = isSelectionMode,
                    selectedIds = selectedIds,
                    bottomPadding = if (isSelectionMode) 14.dp else DockListPadding,
                    highlightQuery = searchQuery,
                    parentPathById = parentPathById,
                    onProperties = { node ->
                        val parent = searchHitById[node.id]?.parentHomeSegments ?: currentHomeSegments
                        onFileOperation(FileOperation.Properties, parent, listOf(node))
                    },
                    onItemClick = { node -> handleItemClick(node) },
                    onItemLongClick = { node ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!isSelectionMode) {
                            onSelectedIdsChange(setOf(node.id))
                        } else {
                            toggleSelectItem(node.id)
                        }
                    },
                )
            }
            if (!isSelectionMode) {
                WorkspaceDock(
                    active = if (section == FileToolSection.Project) ToolsSubTool.Projects else ToolsSubTool.Files,
                    onSelect = onSelectSubTool,
                    onCreate = { onRequestCreateEntry(isProjectRoot) },
                    onUp = if (sectionPath.isEmpty()) null else ::navigateUp,
                ) {
                    if (sectionPath.isNotEmpty()) {
                        DockAction("根目录", AppColors.OnSurface, ::navigateToRoot) { tint, size ->
                            FileFolderIcon(tint, size)
                        }
                    } else when (section) {
                        FileToolSection.Directory -> DockAction("应用", AppColors.Primary, onStorageSwitch) { tint, size ->
                            HomeHouseIcon(tint, size)
                        }
                        FileToolSection.SystemStorage -> DockAction("系统", AppColors.Primary, onStorageSwitch) { tint, size ->
                            SystemStorageIcon(tint, size)
                        }
                        FileToolSection.Project -> Unit
                    }
                }
            }
        }

        if (isSelectionMode) {
            FileSelectionBottomPanel(
                selectedCount = selectedNodes.size,
                availability = availability,
                onSelectAll = {
                    onSelectedIdsChange(displayedEntries.map { it.id }.toSet())
                },
                onCancel = {
                    onSelectedIdsChange(emptySet())
                },
                onOperationClick = { op ->
                    val actionParent = effectiveActionParentSegments ?: return@FileSelectionBottomPanel
                    onFileOperation(op, actionParent, selectedNodes)
                },
            )
        }
    }
}

@Composable
private fun FileToolTopHeader(
    sectionTitle: String,
    viewMode: FileViewMode,
    sortOrder: EntrySortOrder,
    typeFilter: FileTypeFilter,
    onToggleViewMode: () -> Unit,
    onSelectSortOrder: (EntrySortOrder) -> Unit,
    onSelectTypeFilter: (FileTypeFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = sectionTitle,
            color = AppColors.OnSurface,
            fontFamily = AppColors.UiFontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val toggleInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(48.dp).clip(CircleShape)
                    .clickable(
                        interactionSource = toggleInteraction,
                        indication = androidx.compose.material3.ripple(),
                        role = androidx.compose.ui.semantics.Role.Button,
                        onClick = onToggleViewMode,
                    ).semantics { contentDescription = if (viewMode == FileViewMode.List) "网格视图" else "列表视图" },
                contentAlignment = Alignment.Center,
            ) {
                if (viewMode == FileViewMode.List) {
                    GridToggleIcon(
                        color = AppColors.OnSurface.copy(alpha = 0.88f),
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    ListToggleIcon(
                        color = AppColors.OnSurface.copy(alpha = 0.88f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            EntrySortDropdownButton(
                selectedOrder = sortOrder,
                onSelectOrder = onSelectSortOrder,
            )

            FileTypeFilterDropdownButton(
                selectedFilter = typeFilter,
                onSelectFilter = onSelectTypeFilter,
            )
        }
    }
}

@Composable
fun FileTypeFilterDropdownButton(
    selectedFilter: FileTypeFilter,
    onSelectFilter: (FileTypeFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val menuShape = remember { RoundedCornerShape(14.dp) }
    val itemShape = remember { RoundedCornerShape(9.dp) }
    val buttonInteraction = remember { MutableInteractionSource() }
    val popupOffsetYPx = remember(density) { with(density) { 42.dp.roundToPx() } }

    val isFiltered = selectedFilter != FileTypeFilter.All
    val iconTint = if (expanded || isFiltered) {
        AppColors.Primary
    } else {
        AppColors.OnSurface.copy(alpha = 0.88f)
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(48.dp).clip(CircleShape)
                .clickable(
                    interactionSource = buttonInteraction,
                    indication = androidx.compose.material3.ripple(),
                    onClick = { expanded = !expanded },
                )
                .semantics { contentDescription = "筛选模式：${selectedFilter.label}" },
            contentAlignment = Alignment.Center,
        ) {
            FileFilterIcon(
                color = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }

        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, popupOffsetYPx),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                val groups = remember {
                    listOf(
                        listOf(FileTypeFilter.All),
                        listOf(
                            FileTypeFilter.Image,
                            FileTypeFilter.Video,
                            FileTypeFilter.Audio,
                            FileTypeFilter.Document,
                            FileTypeFilter.Archive,
                        ),
                        listOf(FileTypeFilter.Other),
                    )
                }
                Column(
                    modifier = Modifier
                        .width(168.dp)
                        .tactileSurface(
                            shape = menuShape,
                            elevation = 3.dp,
                            bottomColor = AppColors.SurfaceContainer,
                        )
                        .padding(vertical = 6.dp),
                ) {
                    groups.forEachIndexed { groupIndex, groupItems ->
                        if (groupIndex > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .height(0.6.dp)
                                    .background(AppColors.OutlineVariant),
                            )
                        }
                        for (option in groupItems) {
                            val isSelected = option == selectedFilter
                            val rowInteraction = remember { MutableInteractionSource() }
                            val semanticColor = when (option) {
                                FileTypeFilter.All -> AppColors.Primary
                                FileTypeFilter.Image -> AppColors.Primary
                                FileTypeFilter.Video -> AppColors.Tertiary
                                FileTypeFilter.Audio -> AppColors.Error
                                FileTypeFilter.Document -> AppColors.Primary
                                FileTypeFilter.Archive -> AppColors.Primary
                                FileTypeFilter.Other -> if (isSelected) AppColors.Primary else AppColors.OnSurfaceVariant
                            }
                            val optionIconTint = if (isSelected) semanticColor else semanticColor.copy(alpha = 0.86f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp)
                                    .height(38.dp)
                                    .clip(itemShape)
                                    .background(
                                        if (isSelected) {
                                            AppColors.Primary.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable(
                                        interactionSource = rowInteraction,
                                        indication = null,
                                    ) {
                                        onSelectFilter(option)
                                        expanded = false
                                    }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                ) {
                                    FileTypeFilterOptionIcon(
                                        filter = option,
                                        color = optionIconTint,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = option.label,
                                        style = TextStyle(
                                            color = if (isSelected) {
                                                AppColors.Primary
                                            } else {
                                                AppColors.OnSurface
                                            },
                                            fontFamily = AppColors.UiFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                if (isSelected) {
                                    Canvas(modifier = Modifier.size(14.dp)) {
                                        val checkPath = Path().apply {
                                            moveTo(size.width * 0.16f, size.height * 0.52f)
                                            lineTo(size.width * 0.42f, size.height * 0.78f)
                                            lineTo(size.width * 0.84f, size.height * 0.26f)
                                        }
                                        drawPath(
                                            path = checkPath,
                                            color = AppColors.Primary,
                                            style = Stroke(
                                                width = 1.9.dp.toPx(),
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SortOrderOptionIcon(order: EntrySortOrder, color: Color, modifier: Modifier = Modifier) {
    val icon = when (order) {
        EntrySortOrder.NewestFirst, EntrySortOrder.NameDesc, EntrySortOrder.SizeDesc -> Icons.Outlined.ArrowDownward
        else -> Icons.Outlined.ArrowUpward
    }
    Icon(icon, null, modifier, tint = color)
}

@Composable
fun FileTypeFilterOptionIcon(filter: FileTypeFilter, color: Color, modifier: Modifier = Modifier) {
    val icon = when (filter) {
        FileTypeFilter.All -> Icons.Outlined.SelectAll
        FileTypeFilter.Image -> Icons.Outlined.Image
        FileTypeFilter.Video -> Icons.Outlined.Movie
        FileTypeFilter.Audio -> Icons.Outlined.MusicNote
        FileTypeFilter.Document -> Icons.Outlined.Description
        FileTypeFilter.Archive -> Icons.Outlined.FolderZip
        FileTypeFilter.Other -> Icons.Outlined.InsertDriveFile
    }
    Icon(icon, null, modifier, tint = color)
}

@Composable
fun EntrySortDropdownButton(
    selectedOrder: EntrySortOrder,
    onSelectOrder: (EntrySortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val menuShape = remember { RoundedCornerShape(14.dp) }
    val itemShape = remember { RoundedCornerShape(9.dp) }
    val buttonInteraction = remember { MutableInteractionSource() }
    val popupOffsetYPx = remember(density) { with(density) { 42.dp.roundToPx() } }

    val iconTint = if (expanded || selectedOrder != EntrySortOrder.NewestFirst) {
        AppColors.Primary
    } else {
        AppColors.OnSurface.copy(alpha = 0.88f)
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(48.dp).clip(CircleShape)
                .clickable(
                    interactionSource = buttonInteraction,
                    indication = androidx.compose.material3.ripple(),
                    onClick = { expanded = !expanded },
                )
                .semantics { contentDescription = "排序方式：${selectedOrder.label}" },
            contentAlignment = Alignment.Center,
        ) {
            NotesSortIcon(
                color = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }

        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, popupOffsetYPx),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                val groups = remember {
                    listOf(
                        listOf(EntrySortOrder.NewestFirst, EntrySortOrder.OldestFirst),
                        listOf(EntrySortOrder.NameAsc, EntrySortOrder.NameDesc),
                        listOf(EntrySortOrder.SizeDesc, EntrySortOrder.SizeAsc),
                    )
                }
                Column(
                    modifier = Modifier
                        .width(178.dp)
                        .tactileSurface(
                            shape = menuShape,
                            elevation = 3.dp,
                            bottomColor = AppColors.SurfaceContainer,
                        )
                        .padding(vertical = 6.dp),
                ) {
                    groups.forEachIndexed { groupIndex, groupItems ->
                        if (groupIndex > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .height(0.6.dp)
                                    .background(AppColors.OutlineVariant),
                            )
                        }
                        for (option in groupItems) {
                            val isSelected = option == selectedOrder
                            val rowInteraction = remember { MutableInteractionSource() }
                            val semanticColor = when (option) {
                                EntrySortOrder.NewestFirst, EntrySortOrder.OldestFirst -> AppColors.Primary
                                EntrySortOrder.NameAsc, EntrySortOrder.NameDesc -> AppColors.Tertiary
                                EntrySortOrder.SizeDesc, EntrySortOrder.SizeAsc -> AppColors.Primary
                            }
                            val optionIconTint = if (isSelected) semanticColor else semanticColor.copy(alpha = 0.86f)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp)
                                    .height(38.dp)
                                    .clip(itemShape)
                                    .background(
                                        if (isSelected) {
                                            AppColors.Primary.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable(
                                        interactionSource = rowInteraction,
                                        indication = null,
                                    ) {
                                        onSelectOrder(option)
                                        expanded = false
                                    }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                ) {
                                    SortOrderOptionIcon(
                                        order = option,
                                        color = optionIconTint,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = option.label,
                                        style = TextStyle(
                                            color = if (isSelected) {
                                                AppColors.Primary
                                            } else {
                                                AppColors.OnSurface
                                            },
                                            fontFamily = AppColors.UiFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                    )
                                }
                                if (isSelected) {
                                    Canvas(modifier = Modifier.size(14.dp)) {
                                        val checkPath = Path().apply {
                                            moveTo(size.width * 0.16f, size.height * 0.52f)
                                            lineTo(size.width * 0.42f, size.height * 0.78f)
                                            lineTo(size.width * 0.84f, size.height * 0.26f)
                                        }
                                        drawPath(
                                            path = checkPath,
                                            color = AppColors.Primary,
                                            style = Stroke(
                                                width = 1.9.dp.toPx(),
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilePathBar(
    section: FileToolSection,
    displayPath: String,
    canNavigateUp: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(15.dp) }
    val interactionSource = remember { MutableInteractionSource() }
    val badgeTint = when (section) {
        FileToolSection.Directory -> AppColors.Primary
        FileToolSection.Project -> AppColors.Tertiary
        FileToolSection.SystemStorage -> AppColors.Primary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
            )
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LeadingIcon(tintColor = badgeTint, size = 38.dp) {
            when (section) {
                FileToolSection.Directory -> HomeHouseIcon(badgeTint, Modifier.size(19.dp))
                FileToolSection.Project -> ProjectFolderIcon(badgeTint, Modifier.size(23.dp))
                FileToolSection.SystemStorage -> SystemStorageIcon(badgeTint, Modifier.size(19.dp))
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = displayPath,
            modifier = Modifier.weight(1f),
            style = TextStyle(
                color = if (canNavigateUp) {
                    AppColors.OnSurface
                } else {
                    AppColors.OnSurfaceVariant
                },
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
        )

        Spacer(modifier = Modifier.width(8.dp))

        ChevronRightSmallIcon(
            color = AppColors.OnSurfaceVariant,
            modifier = Modifier.size(14.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListContent(
    entries: List<FileNode>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    bottomPadding: Dp,
    highlightQuery: String = "",
    parentPathById: Map<String, String> = emptyMap(),
    onProperties: (FileNode) -> Unit,
    onItemClick: (FileNode) -> Unit,
    onItemLongClick: (FileNode) -> Unit,
) {
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        LazyGroupedCardList(entries, key = { it.id }, bottomPadding = bottomPadding) { node ->
            val isSelected = node.id in selectedIds
            val interactionSource = remember { MutableInteractionSource() }
            val badgeTint = when (node.type) {
                FileEntryType.Folder -> AppColors.Primary
                FileEntryType.ProjectFolder -> AppColors.Tertiary
                FileEntryType.File -> AppColors.Primary
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GroupedCardRowHeight)
                    .background(
                        if (isSelected) {
                            AppColors.Primary.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        },
                    )
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(),
                        onClick = { onItemClick(node) },
                        onLongClick = { onItemLongClick(node) },
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LeadingIcon(tintColor = badgeTint, size = 38.dp) {
                    FileNodeGlyph(
                        type = node.type,
                        modifier = Modifier.size(23.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val highlightedName = remember(node.name, highlightQuery) {
                        buildSearchHighlightedName(node.name, highlightQuery)
                    }
                    val matchParentPath = parentPathById[node.id]
                    Text(
                        text = highlightedName,
                        style = TextStyle(
                            color = AppColors.OnSurface,
                            fontFamily = AppColors.UiFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val displayTime = matchParentPath ?: remember(node.modifiedAtMs, node.modifiedTime) { node.displayTime }
                        Text(
                            text = displayTime,
                            modifier = if (matchParentPath != null) Modifier.weight(1f, fill = false) else Modifier,
                            style = TextStyle(
                                color = AppColors.OnSurfaceVariant,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (node.displaySize.isNotEmpty()) {
                            Text(
                                text = "·",
                                style = TextStyle(
                                    color = AppColors.OutlineVariant,
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 1,
                            )
                            Text(
                                text = remember(node) { node.displaySize },
                                style = TextStyle(
                                    color = AppColors.OnSurfaceVariant,
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 12.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (isSelectionMode) {
                    SelectionCircleIndicator(
                        isSelected = isSelected,
                        selectedFill = AppColors.Primary,
                        unselectedFill = FileSelectionUncheckedDot,
                        modifier = Modifier.size(21.dp),
                    )
                } else {
                    PropertiesButton(node.name) { onProperties(node) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridContent(
    entries: List<FileNode>,
    isSelectionMode: Boolean,
    selectedIds: Set<String>,
    bottomPadding: Dp,
    highlightQuery: String = "",
    parentPathById: Map<String, String> = emptyMap(),
    onProperties: (FileNode) -> Unit,
    onItemClick: (FileNode) -> Unit,
    onItemLongClick: (FileNode) -> Unit,
) {

    val cellShape = remember { RoundedCornerShape(16.dp) }

    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(count = (entries.size + 1) / 2, key = { row -> entries[row * 2].id }) { row ->
                val firstIndex = row * 2
                val endIndex = minOf(firstIndex + 2, entries.size)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (index in firstIndex until endIndex) {
                        val node = entries[index]
                        key(node.id) {
                            val isSelected = node.id in selectedIds
                            val interactionSource = remember { MutableInteractionSource() }
                            val badgeTint = when (node.type) {
                                FileEntryType.Folder -> AppColors.Primary
                                FileEntryType.ProjectFolder -> AppColors.Tertiary
                                FileEntryType.File -> AppColors.Primary
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 112.dp)
                                    .tactileSurface(
                                        shape = cellShape,
                                        bottomColor = if (isSelected) AppColors.SecondaryContainer else AppColors.SurfaceContainerLow,
                                    )
                                    .combinedClickable(
                                        interactionSource = interactionSource,
                                        indication = androidx.compose.material3.ripple(),
                                        onClick = { onItemClick(node) },
                                        onLongClick = { onItemLongClick(node) },
                                    )
                                    .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    LeadingIcon(tintColor = badgeTint, size = 38.dp) {
                                        FileNodeGlyph(
                                            type = node.type,
                                            modifier = Modifier.size(23.dp),
                                        )
                                    }
                                    if (isSelectionMode) {
                                        SelectionCircleIndicator(
                                            isSelected = isSelected,
                                            selectedFill = AppColors.Primary,
                                            unselectedFill = FileSelectionUncheckedDot,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    } else {
                                        PropertiesButton(node.name) { onProperties(node) }
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    val highlightedName = remember(node.name, highlightQuery) {
                                        buildSearchHighlightedName(node.name, highlightQuery)
                                    }
                                    val matchParentPath = parentPathById[node.id]
                                    Text(
                                        text = highlightedName,
                                        style = TextStyle(
                                            color = AppColors.OnSurface,
                                            fontFamily = AppColors.UiFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (matchParentPath != null) {
                                        Text(
                                            text = matchParentPath,
                                            style = TextStyle(
                                                color = AppColors.OnSurfaceVariant,
                                                fontFamily = FontFamily.SansSerif,
                                                fontSize = 10.5.sp,
                                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Text(
                                                text = remember(node.modifiedAtMs, node.modifiedTime) { node.displayTime },
                                                style = TextStyle(
                                                    color = AppColors.OnSurfaceVariant,
                                                    fontFamily = FontFamily.SansSerif,
                                                    fontSize = 12.sp,
                                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                ),
                                                maxLines = 1,
                                            )
                                            if (node.displaySize.isNotEmpty()) {
                                                Text(
                                                    text = "·",
                                                    style = TextStyle(
                                                        color = AppColors.OutlineVariant,
                                                        fontFamily = FontFamily.SansSerif,
                                                        fontSize = 10.5.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = remember(node) { node.displaySize },
                                                    style = TextStyle(
                                                        color = AppColors.OnSurfaceVariant,
                                                        fontFamily = FontFamily.SansSerif,
                                                        fontSize = 12.sp,
                                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (endIndex - firstIndex == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun FileNodeGlyph(
    type: FileEntryType,
    modifier: Modifier = Modifier,
) {
    when (type) {
        FileEntryType.Folder -> FileFolderIcon(
            color = AppColors.Primary,
            modifier = modifier,
        )
        FileEntryType.ProjectFolder -> ProjectFolderIcon(
            color = AppColors.Tertiary,
            modifier = modifier,
        )
        FileEntryType.File -> FileDocumentIcon(
            color = AppColors.Primary,
            modifier = modifier,
        )
    }
}

@Composable
private fun FileSelectionBottomPanel(
    selectedCount: Int,
    availability: FileActionAvailability,
    onSelectAll: () -> Unit,
    onCancel: () -> Unit,
    onOperationClick: (FileOperation) -> Unit,
) {
    val selectAllInteraction = remember { MutableInteractionSource() }
    val cancelInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "已选 $selectedCount 项",
                style = TextStyle(
                    color = AppColors.OnSurfaceVariant,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 13.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(AppColors.SurfaceContainer.copy(alpha = 0.72f))
                        .border(
                            width = 1.dp,
                            color = AppColors.Primary.copy(alpha = 0.60f),
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = selectAllInteraction,
                            indication = null,
                            onClick = onSelectAll,
                        )
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SelectAllIcon(
                        color = AppColors.Primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "全选",
                        style = TextStyle(
                            color = AppColors.Primary,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }

                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(CircleShape)
                        .background(FileCardSurfaceIdle)
                        .border(
                            width = 1.dp,
                            color = AppColors.OnSurfaceVariant.copy(alpha = 0.38f),
                            shape = CircleShape,
                        )
                        .clickable(
                            interactionSource = cancelInteraction,
                            indication = null,
                            onClick = onCancel,
                        )
                        .padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CancelCrossSmallIcon(
                        color = AppColors.OnSurface,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "取消",
                        style = TextStyle(
                            color = AppColors.OnSurface,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 12.sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectionActionCard(
                label = if (availability.extract) "解压" else "压缩",
                enabled = availability.archive,
                onClick = { onOperationClick(FileOperation.Archive) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                if (availability.extract) OpExtractIcon(iconColor, Modifier.size(19.dp))
                else OpCompressIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "复制",
                enabled = availability.copy,
                onClick = { onOperationClick(FileOperation.Copy) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpCopyIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "移动",
                enabled = availability.move,
                onClick = { onOperationClick(FileOperation.Move) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpMoveScissorsIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "重命名",
                enabled = availability.rename,
                onClick = { onOperationClick(FileOperation.Rename) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpRenamePencilIcon(iconColor, Modifier.size(19.dp))
            }
            SelectionActionCard(
                label = "删除",
                enabled = availability.delete,
                isDanger = true,
                onClick = { onOperationClick(FileOperation.Delete) },
                modifier = Modifier.weight(1f),
            ) { iconColor ->
                OpDeleteTrashIcon(iconColor, Modifier.size(19.dp))
            }
        }
    }
}

@Composable
private fun SelectionActionCard(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDanger: Boolean = false,
    icon: @Composable (Color) -> Unit,
) {
    val cardShape = remember { RoundedCornerShape(14.dp) }
    val interactionSource = remember { MutableInteractionSource() }

    val iconColor = when {
        !enabled -> FileActionDisabledColor
        isDanger -> FileDeleteAccent
        else -> AppColors.OnSurface
    }
    val labelColor = when {
        !enabled -> FileActionDisabledColor
        isDanger -> FileDeleteAccent
        else -> AppColors.OnSurfaceVariant
    }

    Column(
        modifier = modifier
            .height(54.dp)
            .tactileSurface(
                shape = cardShape,
                bottomColor = if (enabled) AppColors.SurfaceContainer else FileActionDisabledBg,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                enabled = enabled,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        icon(iconColor)
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = TextStyle(
                color = labelColor,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}

private fun hasValidFileExtension(rawName: String): Boolean {
    val trimmed = rawName.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.any { it == '/' || it == '\\' }) return false
    val dotIndex = trimmed.lastIndexOf('.')
    if (dotIndex <= 0 || dotIndex >= trimmed.lastIndex) return false
    val ext = trimmed.substring(dotIndex + 1)
    return ext.isNotEmpty() && ext.none { it.isWhitespace() }
}

@Composable
fun CreateFileEntryModal(
    isProjectRootOnly: Boolean,
    existingNames: Set<String> = emptySet(),
    onRequestShowImeWindowMode: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: (name: String, type: FileEntryType) -> Unit,
) {
    var selectedType by remember(isProjectRootOnly) {
        mutableStateOf(
            if (isProjectRootOnly) FileEntryType.ProjectFolder else FileEntryType.File,
        )
    }
    var nameText by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmedName = nameText.trim()
    val isFileMode = selectedType == FileEntryType.File
    val isProjectMode = selectedType == FileEntryType.ProjectFolder
    val suffixViolationMsg = when {
        trimmedName.isEmpty() -> null
        isFileMode && !hasValidFileExtension(trimmedName) -> "缺少文件后缀"
        isProjectMode && trimmedName.contains('.') -> "名称不能含点号"
        else -> null
    }
    val immediateError = when {
        trimmedName.isEmpty() -> null
        else -> {
            val baseError = FileRules.validateSingleEntryName(trimmedName)
            when {
                baseError != null -> baseError
                trimmedName in existingNames -> "名称已存在"
                else -> null
            }
        }
    }
    val validationError = immediateError ?: if (attemptedSubmit) suffixViolationMsg else null
    val canConfirm = trimmedName.isNotEmpty() && immediateError == null && !(attemptedSubmit && suffixViolationMsg != null)
    val showInputErrorBorder = validationError != null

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
        if (trimmedName.isEmpty() || immediateError != null) return
        if (suffixViolationMsg != null) {
            attemptedSubmit = true
            return
        }
        hideIme()
        onConfirm(trimmedName, selectedType)
    }

    AdaptiveBottomSheet(
        onDismiss = onCancel,
        onBeforeDismiss = ::hideIme,
    ) { requestDismiss ->
        SheetTitleHeader(title = if (isProjectRootOnly) "新建项目" else "新建")

        if (!isProjectRootOnly) {
            Spacer(modifier = Modifier.height(12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(FileEntryType.File, FileEntryType.Folder).forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            attemptedSubmit = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) { Text(if (type == FileEntryType.File) "文件" else "目录") }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(UnifiedSheetTokens.InputHeight)
                .clip(UnifiedSheetTokens.InputShape)
                .background(AppColors.Surface)
                .border(
                    width = 1.dp,
                    color = if (showInputErrorBorder) {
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
                    text = when (selectedType) {
                        FileEntryType.ProjectFolder -> "项目名"
                        FileEntryType.Folder -> "目录名"
                        FileEntryType.File -> "文件名"
                    },
                    style = TextStyle(
                        color = AppColors.OnSurfaceVariant,
                        fontFamily = FontFamily.SansSerif,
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
                    fontFamily = FontFamily.SansSerif,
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
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 12.sp,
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
internal fun PropertiesButton(name: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).semantics { contentDescription = "$name 属性" }
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        OpInfoIcon(AppColors.OnSurfaceVariant, Modifier.size(22.dp))
    }
}
