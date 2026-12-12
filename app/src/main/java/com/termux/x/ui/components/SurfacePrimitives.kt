package com.termux.x.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termux.x.ui.theme.LeafGreenDarkColors

fun Modifier.tactileSurface(
    shape: Shape,
    topColor: Color = LeafGreenDarkColors.SurfaceTopHighlight,
    bottomColor: Color = LeafGreenDarkColors.SurfaceContainer,
    rimTopColor: Color = LeafGreenDarkColors.SpecularTopRim,
    rimBottomColor: Color = LeafGreenDarkColors.SpecularBottomRim,
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 0.dp,
): Modifier = this
    .clip(shape)
    .drawWithCache {
        val fillBrush = Brush.verticalGradient(listOf(topColor, bottomColor))
        val rimBrush = Brush.verticalGradient(listOf(rimTopColor, rimBottomColor))
        val outline = shape.createOutline(size, layoutDirection, this)
        val stroke = Stroke(width = 0.9.dp.toPx())
        onDrawBehind {
            drawOutline(outline = outline, brush = fillBrush)
            drawOutline(outline = outline, brush = rimBrush, style = stroke)
        }
    }

fun Modifier.recessedWell(
    shape: Shape,
    inElevatedSurface: Boolean = false,
    backgroundColor: Color? = null,
): Modifier {
    val fill = backgroundColor ?: if (inElevatedSurface) {
        LeafGreenDarkColors.TerminalBackground.copy(alpha = 0.45f)
            .compositeOver(LeafGreenDarkColors.SurfaceContainer)
    } else {
        LeafGreenDarkColors.SurfaceContainer
    }
    val borderColor = if (inElevatedSurface) {
        LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.85f)
    } else {
        LeafGreenDarkColors.SurfaceBorder.copy(alpha = 0.65f)
    }
    return this
        .clip(shape)
        .background(fill)
        .border(width = 0.85.dp, color = borderColor, shape = shape)
}

@Composable
fun SquircleIconBadge(
    tintColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    cornerRadius: Dp = 10.dp,
    content: @Composable () -> Unit,
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(tintColor.copy(alpha = 0.16f))
            .border(
                width = 0.75.dp,
                color = tintColor.copy(alpha = 0.30f),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

internal val GroupedCardRowHeight = 60.dp

@Composable
internal fun <T> LazyGroupedCardList(
    entries: List<T>,
    key: (T) -> Any,
    bottomPadding: Dp = 14.dp,
    row: @Composable (T) -> Unit,
) {
    val density = LocalDensity.current
    val horizontalPadding = 14.dp
    val dividerHeight = 0.6.dp
    val groupShape = remember { RoundedCornerShape(18.dp) }
    val rowPixels = with(density) { GroupedCardRowHeight.roundToPx().toLong() }
    val dividerPixels = with(density) { dividerHeight.roundToPx().toLong() }
    val cardHeight = (entries.size * rowPixels + (entries.size - 1).coerceAtLeast(0) * dividerPixels).toFloat()
    val fill = remember(cardHeight) {
        Brush.verticalGradient(
            listOf(LeafGreenDarkColors.CardTopHighlight, LeafGreenDarkColors.CardBottom),
            endY = cardHeight,
        )
    }
    val rim = remember(cardHeight) {
        Brush.verticalGradient(
            listOf(LeafGreenDarkColors.SpecularTopRim, LeafGreenDarkColors.SpecularBottomRim),
            endY = cardHeight,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, bottom = bottomPadding),
    ) {
        itemsIndexed(entries, key = { _, entry -> key(entry) }) { index, entry ->
            val top = if (index == 0) 18.dp else 0.dp
            val bottom = if (index == entries.lastIndex) 18.dp else 0.dp
            val clipEdges = if (top > 0.dp || bottom > 0.dp) {
                val shape = remember(top, bottom) {
                    RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
                }
                Modifier.clip(shape)
            } else {
                Modifier
            }

            val rowTop = (index * rowPixels + (index - 1).coerceAtLeast(0) * dividerPixels).toFloat()
            Column(
                modifier = Modifier.fillMaxWidth().then(clipEdges).drawWithCache {
                    val stroke = Stroke(width = 0.9.dp.toPx())
                    if (top > 0.dp || bottom > 0.dp) {
                        val outline = groupShape.createOutline(Size(size.width, cardHeight), layoutDirection, this)
                        val cardClip = Path().apply { addOutline(outline) }
                        onDrawBehind {
                            clipRect {
                                translate(top = -rowTop) {
                                    clipPath(cardClip) {
                                        drawOutline(outline, brush = fill)
                                        drawOutline(outline, brush = rim, style = stroke)
                                    }
                                }
                            }
                        }
                    } else {

                        val rowSize = size
                        val rimWidth = stroke.width / 2f
                        val rimSize = Size(rimWidth, size.height)
                        onDrawBehind {
                            translate(top = -rowTop) {
                                drawRect(fill, topLeft = Offset(0f, rowTop), size = rowSize)
                                drawRect(rim, topLeft = Offset(0f, rowTop), size = rimSize)
                                drawRect(rim, topLeft = Offset(rowSize.width - rimWidth, rowTop), size = rimSize)
                            }
                        }
                    }
                },
            ) {
                if (index > 0) {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .padding(start = 60.dp)
                            .height(dividerHeight)
                            .background(LeafGreenDarkColors.HairlineSeparator),
                    )
                }
                row(entry)
            }
        }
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
            .border(0.85.dp, accent.copy(alpha = 0.58f), CircleShape)
            .clickable(interaction, null, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = accent,
                fontFamily = LeafGreenDarkColors.UiFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
        )
    }
}
