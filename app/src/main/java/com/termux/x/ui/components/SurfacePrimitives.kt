package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

fun Modifier.recessedWell(
    shape: Shape,
    inElevatedSurface: Boolean = false,
): Modifier = clip(shape).background(
    if (inElevatedSurface) AppColors.Surface else AppColors.SurfaceContainer,
)

@Composable
fun LeadingIcon(
    tintColor: Color,
    size: Dp,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.size(size).clip(CircleShape).background(tintColor.copy(alpha = 0.10f)),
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
