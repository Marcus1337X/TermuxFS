package com.termux.x.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.NoteGroup
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.AppColors as Palette

private val DockWidth = 168.dp
internal val DockListPadding = 104.dp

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
        icon(tint, Modifier.size(17.dp))
        Text(
            label, color = tint, fontWeight = FontWeight.Medium,
            fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun DockAction(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    DockItem(
        label, if (enabled) tint else UnifiedSheetTokens.DisabledText,
        modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick), icon,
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.width(DockWidth)
            .tactileSurface(CircleShape, Palette.SurfaceContainerHigh),
    ) {
        val button = Modifier.weight(1f)
        DockAction("根目录", Palette.OnSurface, onRoot, button, canReturnRoot) { tint, size ->
            FileFolderIcon(tint, size)
        }
        DockAction("上一级", Palette.OnSurface, onUp, button, canReturnUp) { tint, size ->
            ReturnUpLevelIcon(tint, size)
        }
        DockAction("新建", Palette.Primary, onCreate, button, canCreate) { tint, size ->
            PlusActionIcon(tint, size)
        }
    }
}

@Composable
internal fun GroupAction(name: String, onClick: () -> Unit) {
    DockAction(
        if (name == NoteGroup.AllGroup.name) "分组" else name,
        Palette.Primary, onClick,
        Modifier.semantics { stateDescription = "当前分组，$name" },
    ) { tint, size ->
        GroupIcon(tint, size)
    }
}

@Composable
internal fun BoxScope.WorkspaceDock(
    active: ToolsSubTool,
    onSelect: (ToolsSubTool) -> Unit,
    onCreate: () -> Unit,
    onUp: (() -> Unit)? = null,
    left: @Composable () -> Unit,
) {
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).width(DockWidth)
            .tactileSurface(RoundedCornerShape(24.dp), Palette.SurfaceContainerHigh, elevation = 4.dp)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { left() }
            Box(Modifier.weight(1f)) {
                if (onUp != null) {
                    DockAction("上一级", Palette.OnSurface, onUp) { tint, size ->
                        ReturnUpLevelIcon(tint, size)
                    }
                }
            }
            DockAction("新建", Palette.Primary, onCreate, Modifier.weight(1f)) { tint, size ->
                PlusActionIcon(tint, size)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tabWidth = maxWidth / ToolsSubTool.entries.size
            val offset by animateDpAsState(tabWidth * active.ordinal, tween(160), label = "导航")
            Box(Modifier.matchParentSize()) {
                Box(
                    Modifier.offset(x = offset).width(tabWidth).fillMaxHeight().padding(horizontal = 4.dp, vertical = 2.dp)
                        .tactileSurface(CircleShape, Palette.SecondaryContainer)
                )
            }
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                ToolsSubTool.entries.forEach { tool ->
                    val selected = active == tool
                    val tint = if (selected) Palette.OnSecondaryContainer else Palette.OnSurfaceVariant
                    DockItem(
                        tool.title, tint,
                        Modifier.weight(1f).selectable(selected, role = Role.Tab, onClick = { onSelect(tool) }),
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
    }
}
