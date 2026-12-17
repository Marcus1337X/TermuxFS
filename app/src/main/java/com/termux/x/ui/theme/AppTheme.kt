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
                primary = Color(0xFF89CAFF), onPrimary = Color(0xFF003447),
                tertiary = Color(0xFF8DCFFF),
                surface = Color(0xFF141C25), onSurface = Color(0xFFEDF4FC),
                surfaceContainerLow = Color(0xFF202D39), surfaceContainer = Color(0xFF202D39),
                surfaceContainerHigh = Color(0xFF2A3949), onSurfaceVariant = Color(0xFFB7C7D9),
                secondaryContainer = Color(0xFF173E5D), onSecondaryContainer = Color(0xFFC6EDFF),
                outline = Color(0xFF8295AA), outlineVariant = Color(0xFF425366), error = Color(0xFFFF999F),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF005EA8), onPrimary = Color.White,
                tertiary = Color(0xFF125D99),
                surface = Color(0xFFEDF2F7), onSurface = Color(0xFF192C40),
                surfaceContainerLow = Color.White, surfaceContainer = Color.White,
                surfaceContainerHigh = Color(0xFFF0F5FA), onSurfaceVariant = Color(0xFF4D6073),
                secondaryContainer = Color(0xFFE0EFFF), onSecondaryContainer = Color(0xFF005A9E),
                outline = Color(0xFF8595A5), outlineVariant = Color(0xFFC5D0DB), error = Color(0xFFB32B36),
            )
        }
    }

    val UiFontFamily = FontFamily.SansSerif
    val Surface get() = scheme.surface
    val SurfaceContainerLow get() = scheme.surfaceContainerLow
    val SurfaceContainer get() = scheme.surfaceContainer
    val SurfaceContainerHigh get() = scheme.surfaceContainerHigh
    val Outline get() = scheme.outline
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
