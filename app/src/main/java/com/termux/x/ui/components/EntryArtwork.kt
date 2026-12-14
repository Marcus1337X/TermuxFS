package com.termux.x.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.termux.x.ui.model.FileEntryType

@Composable
internal fun EntryArtwork(type: FileEntryType = FileEntryType.File, iconSize: Dp = 36.dp) {
    Canvas(Modifier.size(iconSize)) {
        scale(size.minDimension / 38f, pivot = Offset.Zero) {
            val radius = CornerRadius(2.5f)
            if (type == FileEntryType.File) {
                val page = Path().apply {
                    moveTo(10f, 3f)
                    lineTo(22f, 3f)
                    lineTo(32f, 13f)
                    lineTo(32f, 31f)
                    quadraticTo(32f, 35f, 28f, 35f)
                    lineTo(10f, 35f)
                    quadraticTo(6f, 35f, 6f, 31f)
                    lineTo(6f, 7f)
                    quadraticTo(6f, 3f, 10f, 3f)
                    close()
                }
                drawPath(page, Color(0xFFFAFCFF))
                drawPath(page, Color(0xFFA4AFBB), style = Stroke(0.7f))
                val fold = Path().apply {
                    moveTo(22f, 3f)
                    lineTo(22f, 10f)
                    quadraticTo(22f, 13f, 25f, 13f)
                    lineTo(32f, 13f)
                    close()
                }
                drawPath(fold, Color(0xFFBBCFE2))
                drawRoundRect(Color(0xFF287CC1), Offset(4f, 17f), Size(5f, 12f), CornerRadius(1f))
                repeat(3) { line ->
                    val y = 17f + line * 5f
                    drawLine(Color(0xFF5F7E98), Offset(12f, y), Offset(if (line == 2) 21f else 26f, y), 1.8f, StrokeCap.Round)
                }
            } else {
                val project = type == FileEntryType.ProjectFolder
                val base = if (project) Color(0xFF175FA4) else Color(0xFFE6A23F)
                val front = if (project) Color(0xFF438DC1) else Color(0xFFF7CA60)
                drawRoundRect(base, Offset(2f, 6f), Size(16f, 15f), radius)
                drawRoundRect(base, Offset(2f, 9f), Size(34f, 23f), radius)
                drawRoundRect(Color(0xFFFFFEF6), Offset(5f, 11f), Size(28f, 16f), CornerRadius(2f))
                drawRoundRect(front, Offset(2f, 14f), Size(34f, 19f), radius)
                if (project) {
                    for (side in listOf(-1f, 1f)) {
                        val tip = Offset(19f + side * 7f, 23.5f)
                        for (y in listOf(20f, 27f)) {
                            drawLine(Color.White, tip, Offset(19f + side * 3f, y), 2f, StrokeCap.Round)
                        }
                    }
                }
            }
        }
    }
}
