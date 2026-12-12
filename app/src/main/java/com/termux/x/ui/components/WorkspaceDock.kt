package com.termux.x.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.NoteGroup
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.LeafGreenDarkColors as Palette

@Composable
private fun DockRow(
    modifier: Modifier,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
    center: @Composable () -> Unit,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { left() }
        Box(Modifier.weight(2f)) { center() }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { right() }
    }
}

@Composable
private fun DockItem(
    label: String,
    tint: Color,
    modifier: Modifier,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    Column(
        modifier.heightIn(min = 48.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        icon(tint, Modifier.size(19.dp))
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
        modifier.width(216.dp)
            .tactileSurface(CircleShape, Palette.FloatingButtonTop, Palette.FloatingButtonBottom),
    ) {
        val button = Modifier.weight(1f)
        DockAction("根目录", Palette.TextPrimary, onRoot, button, canReturnRoot) { tint, size ->
            FileFolderIcon(tint, size)
        }
        DockAction("上一级", Palette.TextPrimary, onUp, button, canReturnUp) { tint, size ->
            ReturnUpLevelIcon(tint, size)
        }
        DockAction("新建", Palette.AccentBlue, onCreate, button, canCreate) { tint, size ->
            PlusActionIcon(tint, size)
        }
    }
}

@Composable
internal fun DirectoryActions(onRoot: () -> Unit, onUp: () -> Unit) {
    val button = Modifier.width(60.dp)
        .tactileSurface(CircleShape, Palette.FloatingButtonTop, Palette.FloatingButtonBottom)
    DockRow(
        modifier = Modifier.padding(bottom = 6.dp),
        left = {
            DockAction("根目录", Palette.TextPrimary, onRoot, button) { tint, size ->
                FileFolderIcon(tint, size)
            }
        },
        right = {
            DockAction("上一级", Palette.TextPrimary, onUp, button) { tint, size ->
                ReturnUpLevelIcon(tint, size)
            }
        },
        center = {},
    )
}

@Composable
internal fun GroupAction(name: String, onClick: () -> Unit) {
    DockAction(
        if (name == NoteGroup.AllGroup.name) "分组" else name,
        Palette.AccentAmber, onClick,
        Modifier.semantics { stateDescription = "当前分组，$name" },
    ) { tint, size ->
        Box(size) {
            FileFolderIcon(tint.darken(0.4f), Modifier.size(16.dp).align(Alignment.TopEnd))
            FileFolderIcon(tint, Modifier.size(16.dp).align(Alignment.BottomStart))
        }
    }
}

@Composable
internal fun WorkspaceDock(
    active: ToolsSubTool,
    onSelect: (ToolsSubTool) -> Unit,
    onCreate: () -> Unit,
    left: @Composable () -> Unit,
) {
    DockRow(
        modifier = Modifier.padding(top = 8.dp, bottom = 18.dp).recessedWell(CircleShape),
        left = left,
        right = {
            DockAction("新建", Palette.AccentBlue, onCreate) { tint, size ->
                PlusActionIcon(tint, size)
            }
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val tabWidth = maxWidth / ToolsSubTool.entries.size
            val offset by animateDpAsState(tabWidth * active.ordinal, tween(160), label = "导航")
            Box(Modifier.matchParentSize()) {
                Box(
                    Modifier.offset(x = offset).width(tabWidth).fillMaxHeight().padding(3.dp)
                        .tactileSurface(CircleShape, Palette.CapsuleSliderTop, Palette.CapsuleSliderBottom)
                )
            }
            Row(Modifier.fillMaxWidth().selectableGroup()) {
                ToolsSubTool.entries.forEach { tool ->
                    val selected = active == tool
                    val tint = if (!selected) Palette.TextSecondary else when (tool) {
                        ToolsSubTool.Files -> Palette.AccentAmber
                        ToolsSubTool.Projects -> Palette.AccentPurple
                        ToolsSubTool.Notes -> Palette.AccentCyan
                    }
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
