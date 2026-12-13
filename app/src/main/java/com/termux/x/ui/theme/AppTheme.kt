package com.termux.x.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

object AppColors {
    var scheme = lightColorScheme()
        private set

    fun configure(context: Context) {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        scheme = if (mode == Configuration.UI_MODE_NIGHT_YES) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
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
