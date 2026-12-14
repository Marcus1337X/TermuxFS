package com.termux.x.ui.editor

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

internal object EditorColors {
    val Background = Color(0xFF1A1B26)
    val SurfaceContainer = Color(0xFF24283B)
    val SurfaceTopHighlight = Color(0xFF292E42)
    val SurfaceBorder = Color(0xFF414868)
    val HairlineSeparator = SurfaceBorder.copy(alpha = 0.45f)
    val SubtleBorder = SurfaceBorder.copy(alpha = 0.72f)
    val InnerCardBg = SurfaceContainer.copy(alpha = 0.52f)
    val AccentBlue = Color(0xFF7AA2F7)
    val AccentAmber = Color(0xFFE0AF68)
    val AccentPurple = Color(0xFFBB9AF7)
    val DangerAccent = Color(0xFFF7768E)
    val TextPrimary = Color(0xFFC0CAF5)
    val TextSecondary = Color(0xFFA9B1D6)
    val TextMuted = Color(0xFF929BC3)
    val UiFontFamily = FontFamily.SansSerif

    val Scheme = darkColorScheme(
        primary = AccentBlue,
        onPrimary = Background,
        secondary = AccentPurple,
        onSecondary = Background,
        tertiary = AccentAmber,
        background = Background,
        onBackground = TextPrimary,
        surface = SurfaceContainer,
        surfaceContainer = SurfaceContainer,
        surfaceVariant = SurfaceTopHighlight,
        onSurface = TextPrimary,
        onSurfaceVariant = TextSecondary,
        outline = SurfaceBorder,
        outlineVariant = SurfaceBorder,
        error = DangerAccent,
    )
}
