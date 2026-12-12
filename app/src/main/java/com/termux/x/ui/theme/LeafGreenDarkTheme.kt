package com.termux.x.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

object LeafGreenDarkColors {

    val TerminalBackground = Color(0xFF1A1B26)
    val InputBackground = Color(0xFF1A1B26)
    val ElevatedSurface = Color(0xFF24283B)
    val SurfaceContainer = Color(0xFF24283B)
    val SurfaceTopHighlight = Color(0xFF292E42)
    val SurfaceBorder = Color(0xFF414868)

    val SheetTopHighlight = Color(0xFF292E42)
    val CardTopHighlight = Color(0xFF292E42)
    val CardBottom = Color(0xFF24283B)
    val CapsuleTopHighlight = Color(0xFF292E42)
    val CapsuleBottom = Color(0xFF24283B)
    val CapsuleSliderTop = Color(0xFF292E42)
    val CapsuleSliderBottom = Color(0xFF24283B)
    val SelectedCardTop = Color(0xFF292E42)
    val SelectedCardBottom = Color(0xFF24283B)
    val PrimaryButtonTop = Color(0xFF292E42)
    val PrimaryButtonBottom = Color(0xFF24283B)
    val PrimaryButtonText = Color(0xFF7AA2F7)
    val DangerButtonTop = Color(0xFF292E42)
    val FloatingButtonTop = Color(0xFF292E42)
    val FloatingButtonBottom = Color(0xFF24283B)

    val SpecularTopRim = Color(0xFFC0CAF5).copy(alpha = 0.18f)
    val SpecularBottomRim = Color(0xFF414868).copy(alpha = 0.85f)
    val HairlineSeparator = Color(0xFF414868).copy(alpha = 0.45f)

    val EditorBackground = Color(0xFF1A1B26)
    val EditorGutterBackground = Color(0xFF24283B)
    val EditorBarBackground = Color(0xFF24283B)

    val PrimaryGreen = Color(0xFF7AA2F7)
    val InputBorder = Color(0xFF7AA2F7)
    val CommandHighlight = Color(0xFF7AA2F7)
    val InputCursor = Color(0xFF7AA2F7)

    val AccentBlue = Color(0xFF7AA2F7)
    val AccentGreen = Color(0xFF9ECE6A)
    val AccentAmber = Color(0xFFE0AF68)
    val AccentAmberDeep = Color(0xFFE0AF68).copy(alpha = 0.72f)
    val AccentPurple = Color(0xFFBB9AF7)
    val AccentPurpleDeep = Color(0xFFBB9AF7).copy(alpha = 0.72f)
    val AccentCyan = Color(0xFF7AA2F7)
    val AccentSilver = Color(0xFFC0CAF5)

    val DangerFill = Color(0xFF24283B)
    val DangerAccent = Color(0xFFF7768E)
    val DangerBorder = Color(0xFFF7768E).copy(alpha = 0.72f)

    val KeyWell = Color(0xFF1A1B26)
    val KeyBorderIdle = Color(0xFF414868)
    val KeyTopHighlight = Color(0xFF565F89)
    val KeyActiveSurface = Color(0xFF292E42)
    val KeyPressedSurface = Color(0xFF292E42)

    val TextPrimary = Color(0xFFC0CAF5)
    val TextSecondary = Color(0xFFA9B1D6)
    val TextMuted = Color(0xFF565F89)

    val UiFontFamily = FontFamily.SansSerif
}

private val ModernSlateColorScheme = darkColorScheme(
    primary = LeafGreenDarkColors.AccentBlue,
    onPrimary = LeafGreenDarkColors.TerminalBackground,
    secondary = LeafGreenDarkColors.AccentPurple,
    onSecondary = LeafGreenDarkColors.TerminalBackground,
    tertiary = LeafGreenDarkColors.AccentAmber,
    background = LeafGreenDarkColors.TerminalBackground,
    onBackground = LeafGreenDarkColors.TextPrimary,
    surface = LeafGreenDarkColors.SurfaceContainer,
    onSurface = LeafGreenDarkColors.TextPrimary,
    surfaceVariant = LeafGreenDarkColors.SurfaceTopHighlight,
    onSurfaceVariant = LeafGreenDarkColors.TextSecondary,
    outline = LeafGreenDarkColors.SurfaceBorder,
    error = LeafGreenDarkColors.DangerAccent,
)

private val AppTypography = Typography(
    bodyMedium = TextStyle(
        fontFamily = LeafGreenDarkColors.UiFontFamily,
        color = LeafGreenDarkColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = LeafGreenDarkColors.UiFontFamily,
        color = LeafGreenDarkColors.TextPrimary,
    ),
)

@Composable
fun TermuxXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ModernSlateColorScheme,
        typography = AppTypography,
        content = content,
    )
}
