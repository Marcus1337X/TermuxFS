package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.theme.AppColors

fun Modifier.tactileSurface(
    shape: Shape,
    bottomColor: Color = AppColors.SurfaceContainer,
    elevation: Dp = 0.dp,
): Modifier = shadow(elevation, shape).clip(shape).background(bottomColor)

internal fun Modifier.glassSurface(shape: Shape, elevation: Dp): Modifier {
    val top = lerp(AppColors.SurfaceContainer, Color.White, 0.055f)
    return shadow(elevation, shape, ambientColor = Color(0xFF223C68), spotColor = Color(0xFF213553))
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top.copy(alpha = 0.97f), AppColors.SurfaceContainerHigh.copy(alpha = 0.94f))))
        .border(0.75.dp, AppColors.OutlineVariant.copy(alpha = 0.62f), shape)
}

internal fun Modifier.searchSurface(): Modifier {
    val shape = RoundedCornerShape(17.dp)
    return clip(shape)
        .background(Brush.verticalGradient(listOf(
            lerp(AppColors.SurfaceContainerHigh, AppColors.OutlineVariant, 0.16f),
            AppColors.SurfaceContainerHigh,
        ), endY = 18f))
        .border(0.75.dp, AppColors.OutlineVariant.copy(alpha = 0.62f), shape)
}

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

internal val GroupedCardRowHeight = 64.dp

@Composable
internal fun <T> LazyGroupedCardList(
    entries: List<T>,
    key: (T) -> Any,
    bottomPadding: Dp = 14.dp,
    row: @Composable (T) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        items(entries, key = key) { entry -> row(entry) }
    }
}

@Composable
internal fun ScopeToggleChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 28.dp,
    onClickLabel: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.15f))
            .clickable(interaction, null, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = accent,
                fontFamily = AppColors.UiFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}
