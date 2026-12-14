package com.termux.x.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.model.ToolsSubTool
import com.termux.x.ui.theme.AppColors as Palette
import kotlin.math.abs

private val DrawerHandleHeight = 16.dp
private val DrawerBodyHeight = 48.dp
private val NavigationHeight = 56.dp

internal class WorkspaceDrawer {
    var expanded by mutableStateOf(false)
    val listPadding get() = NavigationHeight + DrawerHandleHeight +
        (if (expanded) DrawerBodyHeight else 0.dp)
}

private fun Modifier.drawerGestures(drawer: WorkspaceDrawer, settled: Boolean) = pointerInput(drawer, settled) {
    val slop = viewConfiguration.touchSlop
    val threshold = maxOf(12.dp.toPx(), slop * 1.25f)
    val handleBottom = DrawerHandleHeight.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(pass = PointerEventPass.Initial)
        val onHandle = down.position.y < handleBottom
        if (onHandle) down.consume()
        if (!settled) return@awaitEachGesture
        val opening = !drawer.expanded
        var moved = false
        var furthest = 0f
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.singleOrNull()
            if (change == null || change.id != down.id || change.isConsumed) {
                event.changes.forEach { it.consume() }
                return@awaitEachGesture
            }
            val delta = change.position - down.position
            val travel = if (opening) -delta.y else delta.y
            if (delta.getDistance() > slop) moved = true
            if (onHandle || moved) change.consume()
            if (moved) {
                furthest = maxOf(furthest, travel)
                if (furthest - travel > slop || travel < abs(delta.x) * 1.2f) return@awaitEachGesture
            }
            if (!change.pressed) {
                val tap = onHandle && !moved &&
                    change.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                if (tap || travel >= threshold) drawer.expanded = opening
                return@awaitEachGesture
            }
        }
    }
}

@Composable
private fun DrawerHandle(drawer: WorkspaceDrawer, progress: Float, settled: Boolean) {
    val ink = Palette.OnSurfaceVariant
    Box(
        Modifier.fillMaxWidth().height(DrawerHandleHeight)
            .clickable(enabled = settled, role = Role.Button) { drawer.expanded = !drawer.expanded }
            .semantics {
                contentDescription = if (drawer.expanded) "收起抽屉" else "展开抽屉"
                stateDescription = if (drawer.expanded) "已展开" else "已收起"
            }
            .background(Palette.Surface, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Canvas(Modifier.size(32.dp, DrawerHandleHeight).rotate(180f * progress)) {
            val arrow = Path().apply {
                moveTo(6.dp.toPx(), 5.dp.toPx())
                lineTo(center.x, 11.dp.toPx())
                lineTo(26.dp.toPx(), 5.dp.toPx())
            }
            drawPath(arrow, ink, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
internal fun RowScope.DockDivider() {
    Spacer(
        Modifier.align(Alignment.CenterVertically).size(1.dp, 22.dp)
            .background(Palette.OnSurface.copy(alpha = 0.30f), CircleShape),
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
    Box(Modifier.fillMaxWidth().height(DrawerHandleHeight), contentAlignment = Alignment.Center) {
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
            Modifier.fillMaxWidth().height(DrawerBodyHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionControl("全选", Palette.Primary, onSelectAll) { tint, size ->
                SelectAllIcon(tint, size)
            }
            DockDivider()
            SelectionControl("取消", Palette.OnSurface, onCancel) { tint, size ->
                CancelCrossSmallIcon(tint, size)
            }
        }
        Row(
            Modifier.fillMaxWidth().height(NavigationHeight).dockSurface(RoundedCornerShape(8.dp)),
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
            .dockSurface(RoundedCornerShape(8.dp)),
    ) {
        val button = Modifier.weight(1f)
        PickerAction("根目录", Palette.OnSurface, onRoot, button, canReturnRoot) { tint, size ->
            FileFolderIcon(tint, size)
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
        Palette.Primary, onClick, modifier,
    ) { tint, size ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (system) SystemStorageIcon(tint, size) else HomeHouseIcon(tint, size)
            Icon(Icons.Outlined.SwapHoriz, null, Modifier.size(16.dp), tint = tint)
        }
    }
}

@Composable
internal fun RootAction(onClick: () -> Unit, modifier: Modifier) {
    DockAction("根目录", Palette.OnSurface, onClick, modifier) { tint, size ->
        Icon(Icons.Outlined.VerticalAlignTop, null, size, tint = tint)
    }
}

@Composable
internal fun GroupAction(name: String, onClick: () -> Unit, modifier: Modifier) {
    DockAction(
        "分组",
        Palette.Primary, onClick,
        modifier.semantics { stateDescription = "当前分组，$name" },
    ) { tint, size ->
        GroupIcon(tint, size)
    }
}

@Composable
internal fun BoxScope.WorkspaceDock(
    active: ToolsSubTool,
    onSelect: (ToolsSubTool) -> Unit,
    onCreate: () -> Unit,
    drawer: WorkspaceDrawer,
    onUp: (() -> Unit)? = null,
    left: @Composable (Modifier) -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (drawer.expanded) 1f else 0f,
        animationSpec = tween(180),
        label = "抽屉",
    )
    val settled = if (drawer.expanded) progress == 1f else progress == 0f
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .height(NavigationHeight + DrawerHandleHeight + DrawerBodyHeight * progress)
            .drawerGestures(drawer, settled),
        verticalArrangement = Arrangement.Bottom,
    ) {
        DrawerHandle(drawer, progress, settled)
        if (progress > 0f) {
            Box(
                Modifier.weight(1f, fill = false).fillMaxWidth()
                    .height(DrawerBodyHeight * progress).clipToBounds()
                    .pointerInput(drawer) {
                        awaitEachGesture {
                            val down = awaitFirstDown(pass = PointerEventPass.Initial)
                            if (!drawer.expanded || progress < 1f) down.consume()
                        }
                    }
                    .background(Palette.Surface),
            ) {
                QuickActions(onCreate, onUp, left.takeUnless { active == ToolsSubTool.Projects && onUp == null })
            }
        }
        NavigationCapsule(active, onSelect)
    }
}

@Composable
private fun QuickActions(
    onCreate: () -> Unit,
    onUp: (() -> Unit)?,
    left: (@Composable (Modifier) -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().requiredHeight(DrawerBodyHeight)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val button = Modifier.weight(1f).fillMaxHeight()
        if (left != null) {
            left(button)
            DockDivider()
        }
        if (onUp != null) {
            DockAction("上一级", Palette.OnSurface, onUp, button) { tint, size ->
                Icon(Icons.Outlined.ArrowUpward, null, size, tint = tint)
            }
            DockDivider()
        }
        DockAction("新建", Palette.Primary, onCreate, button) { tint, size ->
            PlusActionIcon(tint, size)
        }
    }
}

@Composable
private fun NavigationCapsule(
    active: ToolsSubTool,
    onSelect: (ToolsSubTool) -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(NavigationHeight)
            .dockSurface(RoundedCornerShape(8.dp)),
    ) {
        val tabWidth = maxWidth / ToolsSubTool.entries.size
        val offset by animateDpAsState(tabWidth * active.ordinal, tween(160), label = "导航")
        Box(Modifier.matchParentSize()) {
            Box(
                Modifier.offset(x = offset).width(tabWidth).fillMaxHeight()
                    .wrapContentSize(Alignment.Center).width(84.dp).height(50.dp)
                    .background(Palette.SurfaceContainer, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(Modifier.width(20.dp).height(3.dp).background(Palette.Primary, CircleShape))
            }
        }
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            ToolsSubTool.entries.forEachIndexed { index, tool ->
                if (index > 0) DockDivider()
                val selected = active == tool
                val tint = if (selected) Palette.Primary else Palette.OnSurfaceVariant
                DockItem(
                    tool.title, tint,
                    Modifier.weight(1f).fillMaxHeight().selectable(selected, role = Role.Tab, onClick = { onSelect(tool) }),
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
