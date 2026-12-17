package com.termux.x.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.theme.AppColors
import kotlinx.coroutines.launch

object UnifiedSheetTokens {
    val SheetShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    val FloatingSheetShape = RoundedCornerShape(28.dp)
    val InputShape = RoundedCornerShape(6.dp)
    val CardShape = RoundedCornerShape(8.dp)

    val Background get() = AppColors.SurfaceContainer
    val Border get() = AppColors.OutlineVariant
    val SubtleBorder get() = AppColors.OutlineVariant.copy(alpha = 0.72f)
    val InnerCardBg get() = AppColors.SurfaceContainer.copy(alpha = 0.52f)
    val DisabledBg get() = AppColors.SurfaceContainer.copy(alpha = 0.55f)
    val DangerFill get() = AppColors.ErrorContainer
    val DangerAccent get() = AppColors.Error
    val DangerBorder get() = AppColors.Error

    val ActionButtonHeight = 48.dp
    val InputHeight = 48.dp
    val DialogLift = 24.dp
    val BottomPadding = 16.dp
    val HorizontalPadding = 18.dp
}

@Composable
fun UnifiedSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
        )
    }
}

internal fun sheetRestingLift(screenHeightDp: Int) = (screenHeightDp * 0.13f).coerceIn(88f, 118f).dp

@Composable
fun AdaptiveBottomSheet(
    onDismiss: () -> Unit,
    dismissEnabled: Boolean = true,
    handleBack: Boolean = true,
    onBeforeDismiss: (() -> Unit)? = null,
    extraLift: Dp = 0.dp,
    fullHeight: Boolean = false,
    content: @Composable ColumnScope.(requestDismiss: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val coroutineScope = rememberCoroutineScope()
    val dismissThresholdPx = with(density) { 72.dp.toPx() }
    val restingBottomLiftDp = sheetRestingLift(screenHeightDp)
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val effectiveBottomPaddingPx = if (fullHeight) 0 else maxOf(
        imeBottomPx + with(density) { 14.dp.roundToPx() },
        navBottomPx + with(density) { restingBottomLiftDp.roundToPx() },
    ) + with(density) { extraLift.roundToPx() }
    val effectiveBottomPaddingDp = with(density) { effectiveBottomPaddingPx.toDp() }
    val initialHiddenOffsetPx = with(density) { if (fullHeight) screenHeightDp.dp.toPx() else 360.dp.toPx() }
    var sheetHeightPx by remember { mutableIntStateOf(initialHiddenOffsetPx.toInt()) }
    val offsetY = remember { Animatable(initialHiddenOffsetPx) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        offsetY.animateTo(0f, tween(durationMillis = 190))
    }

    fun requestDismiss() {
        if (isClosing || !dismissEnabled) return
        isClosing = true
        onBeforeDismiss?.invoke()
        coroutineScope.launch {
            val extraDismissOffsetPx = effectiveBottomPaddingPx + with(density) { 28.dp.toPx() }
            offsetY.animateTo(
                targetValue = sheetHeightPx.toFloat().coerceAtLeast(1f) + extraDismissOffsetPx,
                animationSpec = tween(durationMillis = 160),
            )
            onDismiss()
        }
    }

    fun settleDrag(velocityY: Float) {
        if (!dismissEnabled) return
        if (offsetY.value > dismissThresholdPx || velocityY > 750f) {
            requestDismiss()
        } else {
            coroutineScope.launch {
                offsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            }
        }
    }

    if (handleBack) {
        BackHandler(enabled = !isClosing) {
            if (dismissEnabled) requestDismiss()
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (dismissEnabled) {
            coroutineScope.launch {
                offsetY.snapTo((offsetY.value + delta).coerceAtLeast(0f))
            }
        }
    }

    val nestedScroll = remember(dismissThresholdPx, dismissEnabled) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dismissEnabled && available.y < 0f && offsetY.value > 0f) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    val consumed = next - offsetY.value
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (dismissEnabled && available.y > 0f && source == NestedScrollSource.UserInput) {
                    val next = (offsetY.value + available.y).coerceAtLeast(0f)
                    coroutineScope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dismissEnabled && offsetY.value > 0f) {
                    settleDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val alpha = (1f - (offsetY.value / (sheetHeightPx.toFloat() + effectiveBottomPaddingPx).coerceAtLeast(1f)))
                    .coerceIn(0f, 1f) * 0.60f
                drawRect(Color.Black.copy(alpha = alpha))
            }
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                enabled = dismissEnabled,
                onClick = { requestDismiss() },
            )
            .padding(horizontal = if (fullHeight) 0.dp else 10.dp)
            .padding(bottom = effectiveBottomPaddingDp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = (if (fullHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                .graphicsLayer { translationY = offsetY.value }
                .tactileSurface(
                    shape = if (fullHeight) UnifiedSheetTokens.SheetShape else UnifiedSheetTokens.FloatingSheetShape,
                    bottomColor = MaterialTheme.colorScheme.surfaceContainer,
                )
                .nestedScroll(nestedScroll)
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> settleDrag(velocity) },
                )
                .clickable(
                    interactionSource = sheetInteraction,
                    indication = null,
                    onClick = {},
                )
                .padding(
                    start = UnifiedSheetTokens.HorizontalPadding,
                    end = UnifiedSheetTokens.HorizontalPadding,
                    top = 10.dp,
                    bottom = UnifiedSheetTokens.BottomPadding,
                ),
        ) {
            UnifiedSheetDragHandle()
            Spacer(modifier = Modifier.height(8.dp))
            content { requestDismiss() }
        }
    }
}

@Composable
fun SheetTitleHeader(
    title: String,
    trailingText: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.MiddleEllipsis,
                style = TextStyle(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = AppColors.UiFontFamily,
                    fontSize = 12.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
            )
        }
    }
}

@Composable
fun SheetSingleActionButton(
    label: String,
    onClick: () -> Unit,
    isPrimary: Boolean = true,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val size = modifier.fillMaxWidth().heightIn(min = UnifiedSheetTokens.ActionButtonHeight)
    PressSurface(size, CircleShape) { button, source ->
        if (isPrimary) {
            Button(onClick, button, enabled = enabled, interactionSource = source) { Text(label) }
        } else {
            TextButton(onClick, button, enabled = enabled, interactionSource = source) { Text(label) }
        }
    }
}

@Composable
fun SheetDualActionButtons(
    confirmLabel: String,
    cancelLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val size = Modifier.weight(1f).heightIn(min = UnifiedSheetTokens.ActionButtonHeight)
        TextButton(onCancel, size) { Text(cancelLabel) }
        Button(onConfirm, size) { Text(confirmLabel) }
    }
}

@Composable
internal fun WorkspaceDialogActions(
    confirmLabel: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    cancelEnabled: Boolean = true,
    confirmEnabled: Boolean = true,
    isDanger: Boolean = false,
    cancelLabel: String = "取消",
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PressSurface(Modifier.weight(2f).heightIn(min = UnifiedSheetTokens.ActionButtonHeight), CircleShape) { button, source ->
            Button(
                onClick = if (isDanger) onConfirm else onCancel,
                modifier = button,
                interactionSource = source,
                enabled = if (isDanger) confirmEnabled else cancelEnabled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDanger) colors.error.copy(alpha = 0.12f) else colors.surfaceContainerHighest,
                    contentColor = if (isDanger) colors.error else colors.onSurface,
                ),
            ) { Text(if (isDanger) confirmLabel else cancelLabel) }
        }
        PressSurface(Modifier.weight(3f).heightIn(min = UnifiedSheetTokens.ActionButtonHeight), CircleShape) { button, source ->
            Button(
                onClick = if (isDanger) onCancel else onConfirm,
                modifier = button,
                interactionSource = source,
                enabled = if (isDanger) cancelEnabled else confirmEnabled,
                shape = CircleShape,
            ) { Text(if (isDanger) cancelLabel else confirmLabel) }
        }
    }
}
