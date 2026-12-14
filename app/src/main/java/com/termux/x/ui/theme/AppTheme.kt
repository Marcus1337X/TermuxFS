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
                primary = Color(0xFF9ABEFF), onPrimary = Color(0xFF102957),
                tertiary = Color(0xFFBEB1FF),
                surface = Color(0xFF111214), onSurface = Color(0xFFF3F3F5),
                surfaceContainerLow = Color(0xFF1D1E22), surfaceContainer = Color(0xFF202125),
                surfaceContainerHigh = Color(0xFF292A30), onSurfaceVariant = Color(0xFFB6B7C0),
                secondaryContainer = Color(0xFF2B4267), onSecondaryContainer = Color(0xFFE1ECFF),
                outlineVariant = Color(0xFF414249), error = Color(0xFFFFA39D),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF1863CB), onPrimary = Color.White,
                tertiary = Color(0xFF416D84),
                surface = Color(0xFFFAFAFB), onSurface = Color(0xFF191A1E),
                surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFFFFFFF),
                surfaceContainerHigh = Color(0xFFEFEFF2), onSurfaceVariant = Color(0xFF62646E),
                secondaryContainer = Color(0xFFE7F0FC), onSecondaryContainer = Color(0xFF125CB8),
                outlineVariant = Color(0xFFDCDDE3), error = Color(0xFFB72B3B),
            )
        }
    }

    val UiFontFamily = FontFamily.SansSerif
    val Surface get() = scheme.surface
    val SurfaceContainerLow get() = scheme.surfaceContainerLow
    val SurfaceContainer get() = scheme.surfaceContainer
    val SurfaceContainerHigh get() = scheme.surfaceContainerHigh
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
