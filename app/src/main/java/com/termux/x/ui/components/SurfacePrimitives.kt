package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.theme.AppColors

fun Modifier.tactileSurface(
    shape: Shape,
    bottomColor: Color = AppColors.SurfaceContainer,
    elevation: Dp = 0.dp,
): Modifier = shadow(elevation, shape).clip(shape).background(bottomColor)

internal fun Modifier.dockSurface(): Modifier {
    val shape = RoundedCornerShape(8.dp)
    return clip(shape).background(AppColors.SurfaceContainerHigh)
        .border(1.dp, AppColors.DockOutline, shape)
}

internal fun Modifier.explorerField(focused: Boolean = false): Modifier {
    val shape = RoundedCornerShape(6.dp)
    return clip(shape).background(AppColors.SurfaceContainerLow)
        .border(0.75.dp, AppColors.OutlineVariant, shape)
        .drawBehind {
            val stroke = if (focused) 2.dp.toPx() else 1.dp.toPx()
            val y = size.height - stroke / 2
            drawLine(
                if (focused) AppColors.Primary else AppColors.OnSurfaceVariant.copy(alpha = 0.6f),
                Offset(0f, y), Offset(size.width, y), stroke,
            )
        }
}

internal fun Modifier.explorerPane(): Modifier = background(AppColors.SurfaceContainerLow)
    .drawBehind { drawLine(AppColors.OutlineVariant, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }


@Composable
fun LeadingIcon(
    tintColor: Color,
    size: Dp,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(tintColor.copy(alpha = 0.09f)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

internal val WorkspaceMargin = 12.dp
internal val WorkspaceInset = 8.dp
internal val WorkspaceLeadingPadding = WorkspaceMargin + WorkspaceInset
internal val WorkspaceIconSize = 36.dp
internal val GroupedCardRowHeight = 68.dp
internal val EntryIconSize = 46.dp

@Composable
internal fun WorkspaceIconSlot(content: @Composable () -> Unit) {
    Box(
        Modifier.padding(end = 12.dp).size(WorkspaceIconSize),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
internal fun <T> LazyGroupedCardList(
    entries: List<T>,
    state: LazyListState,
    key: (T) -> Any,
    bottomPadding: Dp = 14.dp,
    row: @Composable (T) -> Unit,
) {
    val hairline = with(LocalDensity.current) { 1.toDp() }
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        itemsIndexed(entries, key = { _, entry -> key(entry) }) { index, entry ->
            Column {
                row(entry)
                if (index < entries.lastIndex) {
                    Box(Modifier.fillMaxWidth().padding(start = WorkspaceLeadingPadding + EntryIconSize + 12.dp, end = 18.dp)
                        .height(hairline).background(AppColors.OutlineVariant))
                }
            }
        }
    }
}

@Composable
internal fun ScopeToggleChip(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
) {
    val accent = if (highlighted) AppColors.Primary else AppColors.OnSurfaceVariant
    val background = if (highlighted) accent.copy(alpha = 0.16f) else AppColors.SurfaceContainer.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = accent,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 12.sp,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}
