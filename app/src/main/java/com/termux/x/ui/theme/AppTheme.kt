package com.termux.x.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

object AppColors {
    var scheme = lightColorScheme()
        private set

    fun configure(context: Context) {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        scheme = if (mode == Configuration.UI_MODE_NIGHT_YES) {
            darkColorScheme(
                primary = Color(0xFF60CDFF), onPrimary = Color(0xFF003447),
                tertiary = Color(0xFF8DCFFF),
                surface = Color(0xFF202020), onSurface = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xFF2C2C2C), surfaceContainer = Color(0xFF303030),
                surfaceContainerHigh = Color(0xFF383838), onSurfaceVariant = Color(0xFFC4C4C4),
                secondaryContainer = Color(0xFF263E4A), onSecondaryContainer = Color(0xFFC6EDFF),
                outlineVariant = Color(0xFF494949), error = Color(0xFFFFA39D),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF0067C0), onPrimary = Color.White,
                tertiary = Color(0xFF125D99),
                surface = Color(0xFFF3F3F3), onSurface = Color(0xFF1A1A1A),
                surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFFFFFFF),
                surfaceContainerHigh = Color(0xFFF7F7F7), onSurfaceVariant = Color(0xFF606060),
                secondaryContainer = Color(0xFFE5F3FF), onSecondaryContainer = Color(0xFF005A9E),
                outlineVariant = Color(0xFFDCDCDC), error = Color(0xFFB72B3B),
            )
        }
    }

    val UiFontFamily = FontFamily.SansSerif
    val Surface get() = scheme.surface
    val SurfaceContainerLow get() = scheme.surfaceContainerLow
    val SurfaceContainer get() = scheme.surfaceContainer
    val SurfaceContainerHigh get() = scheme.surfaceContainerHigh
    val DockOutline get() = OnSurface.copy(alpha = 0.42f)
    val OutlineVariant get() = scheme.outlineVariant
    val SecondaryContainer get() = scheme.secondaryContainer
    val Primary get() = scheme.primary
    val Tertiary get() = scheme.tertiary
    val Error get() = scheme.error
    val ErrorContainer get() = scheme.errorContainer
    val OnSurface get() = scheme.onSurface
    val OnSurfaceVariant get() = scheme.onSurfaceVariant
    val OnPrimary get() = scheme.onPrimary
    val OnSecondaryContainer get() = scheme.onSecondaryContainer
}

@Composable
fun TermuxFSTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors.scheme, content = content)
}
