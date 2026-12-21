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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import com.termux.x.ui.model.FileEntryType
import com.termux.x.ui.model.FileTypeFilter

@Composable
internal fun EntryArtwork(
    type: FileEntryType = FileEntryType.File,
    iconSize: Dp = WorkspaceIconSize,
    name: String = "",
) {
    val packageFile = type == FileEntryType.File && FileTypeFilter.isAppPackage(name)
    val archive = type == FileEntryType.File && FileTypeFilter.isArchiveFileName(name)
    Canvas(Modifier.size(iconSize)) {
        scale(size.minDimension / 38f, pivot = Offset.Zero) {
            val radius = CornerRadius(2.5f)
            if (packageFile) {
                drawAppPackage(name.endsWith(".ipa", true) || name.endsWith(".hap", true))
            } else if (archive) {
                drawArchive()
            } else if (type == FileEntryType.File) {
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

private fun DrawScope.drawAppPackage(generic: Boolean) {
    val radius = CornerRadius(7f)
    drawRoundRect(Color(0xFF097354), Offset(3f, 4f), Size(32f, 32f), radius)
    drawRoundRect(Color(0xFF12A477), Offset(3f, 2f), Size(32f, 32f), radius)
    if (generic) {
        drawLine(Color.White, Offset(19f, 9f), Offset(19f, 22f), 3f, StrokeCap.Round)
        for (x in listOf(13f, 25f)) {
            drawLine(Color.White, Offset(x, 16f), Offset(19f, 22f), 3f, StrokeCap.Round)
        }
        drawLine(Color.White, Offset(12f, 27f), Offset(26f, 27f), 2.5f, StrokeCap.Round)
    } else {
        for (side in listOf(-1f, 1f)) {
            drawLine(Color.White, Offset(19f + side * 7f, 10f), Offset(19f + side * 4f, 15f), 1.7f, StrokeCap.Round)
        }
        drawArc(Color.White, 180f, 180f, true, Offset(8f, 13f), Size(22f, 21f))
        for (x in listOf(14f, 24f)) drawCircle(Color(0xFF097354), 1.35f, Offset(x, 19.5f))
    }
}

private fun DrawScope.drawArchive() {
    val radius = CornerRadius(3.5f)
    drawRoundRect(Color(0xFFC47C1E), Offset(5f, 4f), Size(28f, 32f), radius)
    drawRoundRect(Color(0xFFFFCA58), Offset(5f, 2f), Size(28f, 32f), radius)
    drawRoundRect(Color(0xFFFFE098), Offset(5f, 2f), Size(10f, 32f), radius)
    drawRect(Color(0xFFDA9229), Offset(15f, 2f), Size(8f, 32f))
    val metal = Color(0xFF46566C)
    repeat(7) { index ->
        drawRect(metal, Offset(if (index % 2 == 0) 15f else 18f, 2f + 2.5f * index), Size(5f, 2.5f))
    }
    drawRoundRect(metal, Offset(13.5f, 19f), Size(11f, 12f), CornerRadius(2.5f))
    drawRoundRect(Color(0xFFFFE4A0), Offset(16.5f, 24f), Size(5f, 4f), CornerRadius(1f))
}
