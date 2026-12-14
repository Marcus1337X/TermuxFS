package com.termux.x.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.termux.x.ui.model.FileEntryType

@Composable
internal fun EntryArtwork(type: FileEntryType = FileEntryType.File) {
    Canvas(Modifier.size(38.dp)) {
        scale(size.minDimension / 38f, pivot = Offset.Zero) {
            val radius = CornerRadius(4f)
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
                drawPath(page, Brush.verticalGradient(listOf(Color(0xFFF2F5FA), Color(0xFFD9E1ED)), endY = 35f))
                drawPath(page, Color(0xFFBFCCDD), style = Stroke(0.7f))
                val fold = Path().apply {
                    moveTo(22f, 3f)
                    lineTo(22f, 10f)
                    quadraticTo(22f, 13f, 25f, 13f)
                    lineTo(32f, 13f)
                    close()
                }
                drawPath(fold, Color(0xFFA1B1C5))
                repeat(3) { line ->
                    val y = 17f + line * 5f
                    drawLine(Color(0xFF748699), Offset(12f, y), Offset(if (line == 2) 21f else 26f, y), 1.8f, StrokeCap.Round)
                }
            } else {
                val project = type == FileEntryType.ProjectFolder
                val base = if (project) Color(0xFF48718D) else Color(0xFF387ED3)
                val light = if (project) Color(0xFF80A7B8) else Color(0xFF89C6F5)
                drawRoundRect(base, Offset(2f, 6f), Size(16f, 15f), radius)
                drawRoundRect(base, Offset(2f, 9f), Size(34f, 23f), radius)
                drawRoundRect(Color(0xFFEDF5FF), Offset(5f, 11f), Size(28f, 16f), CornerRadius(2f))
                drawRoundRect(Brush.linearGradient(listOf(light, base), Offset(8f, 13f), Offset(18f, 35f)),
                    Offset(2f, 14f), Size(34f, 19f), radius)
                drawRoundRect(Color.White.copy(alpha = 0.32f), Offset(2.5f, 14.5f), Size(33f, 18f), radius, style = Stroke(0.65f))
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
