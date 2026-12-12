package com.termux.x.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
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
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val gap = ((maxWidth - 248.dp) / 4).coerceIn(4.dp, 12.dp)
        Row(
            Modifier.widthIn(max = 344.dp).fillMaxWidth().padding(horizontal = gap),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) { left() }
            Box(Modifier.width(152.dp)) { center() }
            Box(Modifier.weight(1f)) { right() }
        }
    }
}

@Composable
internal fun DockAction(
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color, Modifier) -> Unit,
) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 66.dp)
            .tactileSurface(RoundedCornerShape(21.dp), Palette.FloatingButtonTop, Palette.FloatingButtonBottom)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        icon(tint, Modifier.size(24.dp))
        Text(label, color = tint, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DirectoryActions(onRoot: () -> Unit, onUp: () -> Unit) {
    DockRow(
        modifier = Modifier.padding(bottom = 6.dp),
        left = {
            DockAction("根目录", Palette.TextPrimary, onRoot) { tint, size ->
                FileFolderIcon(tint, size)
            }
        },
        right = {
            DockAction("上一级", Palette.TextPrimary, onUp) { tint, size ->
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
            FileFolderIcon(tint.darken(0.4f), Modifier.size(20.dp).align(Alignment.TopEnd))
            FileFolderIcon(tint, Modifier.size(20.dp).align(Alignment.BottomStart))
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
        modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
        left = left,
        right = {
            DockAction("新建", Palette.AccentBlue, onCreate) { tint, size ->
                PlusActionIcon(tint, size)
            }
        },
    ) {
        val offset by animateDpAsState((active.ordinal * 48).dp, tween(160), label = "导航")
        Box(Modifier.recessedWell(RoundedCornerShape(23.dp)).padding(4.dp)) {
            Box(Modifier.matchParentSize()) {
                Box(Modifier.offset(x = offset).width(48.dp).fillMaxHeight()
                    .tactileSurface(RoundedCornerShape(19.dp), Palette.CapsuleSliderTop, Palette.CapsuleSliderBottom))
            }
            Row(Modifier.selectableGroup()) {
                ToolsSubTool.entries.forEach { tool ->
                    val selected = active == tool
                    val tint = if (!selected) Palette.TextSecondary else when (tool) {
                        ToolsSubTool.Files -> Palette.AccentAmber
                        ToolsSubTool.Projects -> Palette.AccentPurple
                        ToolsSubTool.Notes -> Palette.AccentCyan
                    }
                    Column(
                        Modifier.width(48.dp).heightIn(min = 48.dp)
                            .selectable(selected, role = Role.Tab, onClick = { onSelect(tool) }),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        val size = Modifier.size(19.dp)
                        when (tool) {
                            ToolsSubTool.Files -> FileFolderIcon(tint, size)
                            ToolsSubTool.Projects -> ProjectFolderIcon(tint, size)
                            ToolsSubTool.Notes -> EditToolIcon(tint, size)
                        }
                        Text(tool.title, color = tint, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}
