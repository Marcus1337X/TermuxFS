package com.termux.x.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.R
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.AppColors as Palette

private val HintHeight = 16.dp
private val QuickActionHeight = 44.dp
private val NavigationHeight = 60.dp

@Composable
internal fun DockDivider() {
    Spacer(
        Modifier.width(1.dp).fillMaxHeight().background(Palette.Outline),
    )
}

@Composable
private fun DockItem(
    label: String,
    tint: Color,
    modifier: Modifier,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    Column(
        modifier.heightIn(min = 40.dp).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
    ) {
        icon(tint, Modifier.size(20.dp))
        Text(
            label, color = tint, fontWeight = FontWeight.Medium,
            fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun DockHint(message: String, color: Color = Palette.OnSurfaceVariant) {
    Box(Modifier.fillMaxWidth().height(HintHeight), contentAlignment = Alignment.Center) {
        Text(
            message,
            color = color,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun SelectionPanel(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onCancel: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Palette.Surface)) {
        DockHint("已选 $selectedCount 项")
        Row(
            Modifier.fillMaxWidth().height(QuickActionHeight).dockSurface(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionControl("全选", Palette.OnSurface, onSelectAll) { tint, size ->
                SelectAllIcon(tint, size)
            }
            DockDivider()
            SelectionControl("取消", Palette.OnSurface, onCancel) { tint, size ->
                CancelCrossSmallIcon(tint, size)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(NavigationHeight).dockSurface(),
            content = actions,
        )
    }
}

@Composable
private fun RowScope.SelectionControl(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    Row(
        Modifier.weight(1f).fillMaxHeight().clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        icon(tint, Modifier.size(18.dp))
        Text(label, color = tint, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
internal fun RowScope.SelectionAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isDanger: Boolean = false,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    val tint = when {
        !enabled -> Palette.OnSurfaceVariant.copy(alpha = 0.38f)
        isDanger -> Palette.Error
        else -> Palette.OnSurface
    }
    DockItem(
        label, tint,
        Modifier.weight(1f).fillMaxHeight().clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        icon,
    )
}

@Composable
private fun PickerAction(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    DockItem(
        label, if (enabled) tint else UnifiedSheetTokens.DisabledText,
        modifier.fillMaxHeight().clickable(enabled = enabled, role = Role.Button, onClick = onClick), icon,
    )
}

@Composable
internal fun PickerActions(
    canReturnRoot: Boolean,
    canReturnUp: Boolean,
    canCreate: Boolean,
    onRoot: () -> Unit,
    onUp: () -> Unit,
    onCreate: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(NavigationHeight)
            .dockSurface(),
    ) {
        val button = Modifier.weight(1f)
        PickerAction("根目录", Palette.OnSurface, onRoot, button, canReturnRoot) { tint, size ->
            FluentIcon(R.drawable.fluent_folder_arrow_up, tint, size)
        }
        DockDivider()
        PickerAction("上一级", Palette.OnSurface, onUp, button, canReturnUp) { tint, size ->
            ReturnUpLevelIcon(tint, size)
        }
        DockDivider()
        PickerAction("新建", Palette.Primary, onCreate, button, canCreate) { tint, size ->
            PlusActionIcon(tint, size)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DockAction(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.88f else 1f, tween(if (pressed) 80 else 160), label = "快捷操作",
    )
    Box(modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = { PlainTooltip { Text(label) } },
            state = rememberTooltipState(),
        ) {
            Box(
                Modifier.fillMaxSize().clickable(interaction, null, role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.scale(scale)) { icon(tint, Modifier.size(24.dp)) }
            }
        }
    }
}

@Composable
internal fun StorageAction(system: Boolean, onClick: () -> Unit, modifier: Modifier) {
    DockAction(
        if (system) "切换至应用存储" else "切换至系统存储",
        Palette.OnSurface, onClick, modifier,
    ) { tint, size ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (system) SystemStorageIcon(tint, size) else HomeHouseIcon(tint, size)
            FluentIcon(R.drawable.fluent_arrow_swap, tint, Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun RootAction(onClick: () -> Unit, modifier: Modifier) {
    DockAction("根目录", Palette.OnSurface, onClick, modifier) { tint, size ->
        FluentIcon(R.drawable.fluent_folder_arrow_up, tint, size)
    }
}

@Composable
internal fun GroupAction(name: String, onClick: () -> Unit, modifier: Modifier) {
    DockAction(
        "分组",
        Palette.OnSurface, onClick,
        modifier.semantics { stateDescription = "当前分组，$name" },
    ) { tint, size ->
        GroupIcon(tint, size)
    }
}

internal val QuickActionClearance = QuickActionHeight + 14.dp

@Composable
internal fun BoxScope.QuickActions(
    onCreate: () -> Unit,
    onUp: (() -> Unit)? = null,
    left: (@Composable (Modifier) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val angle by animateFloatAsState(if (expanded) 0f else 180f, tween(180), label = "快捷操作")
    val inset by animateDpAsState(if (expanded) 0.dp else 16.dp, tween(180), label = "箭头位置")
    Box(
        Modifier.align(Alignment.BottomEnd).padding(bottom = 6.dp).height(QuickActionHeight)
            .pointerInput(expanded) {
                val threshold = 24.dp.toPx()
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onDragEnd = {
                        if (distance < -threshold) expanded = true
                        if (distance > threshold) expanded = false
                    },
                    onHorizontalDrag = { _, delta -> distance += delta },
                )
            },
    ) {
        Row(Modifier.padding(start = inset).dockSurface()) {
            Spacer(Modifier.width(QuickActionHeight - inset).fillMaxHeight())
            AnimatedVisibility(
                visible = expanded,
                enter = expandHorizontally(tween(180), expandFrom = Alignment.Start),
                exit = shrinkHorizontally(tween(180), shrinkTowards = Alignment.Start),
            ) {
                Row(Modifier.fillMaxWidth().height(QuickActionHeight)) {
                    DockDivider()
                    val button = Modifier.weight(1f).fillMaxHeight()
                    if (left != null) {
                        left(button)
                        DockDivider()
                    }
                    if (onUp != null) {
                        DockAction("上一级", Palette.OnSurface, onUp, button) { tint, size ->
                            ReturnUpLevelIcon(tint, size)
                        }
                        DockDivider()
                    }
                    DockAction("新建", Palette.Primary, onCreate, button) { tint, size ->
                        PlusActionIcon(tint, size)
                    }
                }
            }
        }
        Box(
            Modifier.size(QuickActionHeight)
                .systemGestureExclusion()
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics { contentDescription = if (expanded) "收起快捷操作" else "展开快捷操作" }
                .padding(start = inset),
            contentAlignment = Alignment.Center,
        ) {
            ChevronRightSmallIcon(Palette.Primary, Modifier.size(22.dp).rotate(angle))
        }
    }
}

@Composable
internal fun WorkspaceDock(
    active: ToolsSubTool,
    onSelect: (ToolsSubTool) -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(NavigationHeight).dockSurface().selectableGroup()) {
        ToolsSubTool.entries.forEachIndexed { index, tool ->
            if (index > 0) DockDivider()
            val selected = active == tool
            val tint = if (selected) Palette.Primary else Palette.OnSurface
            val background by animateColorAsState(
                if (selected) Palette.SecondaryContainer else Palette.SurfaceContainerHigh,
                tween(160), label = "导航",
            )
            DockItem(
                tool.title, tint,
                Modifier.weight(1f).fillMaxHeight().background(background).selectable(selected, role = Role.Tab, onClick = { onSelect(tool) }),
            ) { color, size ->
                when (tool) {
                    ToolsSubTool.Files -> FileFolderIcon(color, size)
                    ToolsSubTool.Projects -> ProjectFolderIcon(color, size)
                    ToolsSubTool.Notes -> EditToolIcon(color, size)
                }
            }
        }
    }
}
