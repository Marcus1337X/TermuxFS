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
                surface = Color(0xFF10151F), onSurface = Color(0xFFEAF0FB),
                surfaceContainerLow = Color(0xFF19212E), surfaceContainer = Color(0xFF1C2534),
                surfaceContainerHigh = Color(0xFF222E40), onSurfaceVariant = Color(0xFFAEBED4),
                secondaryContainer = Color(0xFF2B4267), onSecondaryContainer = Color(0xFFE1ECFF),
                outlineVariant = Color(0xFF39465B), error = Color(0xFFFFA39D),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF245DCC), onPrimary = Color.White,
                tertiary = Color(0xFF7154C7),
                surface = Color(0xFFF8FAFD), onSurface = Color(0xFF182336),
                surfaceContainerLow = Color.White, surfaceContainer = Color(0xFFFDFEFF),
                surfaceContainerHigh = Color(0xFFECF2FA), onSurfaceVariant = Color(0xFF53647B),
                secondaryContainer = Color(0xFFDCEAFF), onSecondaryContainer = Color(0xFF174DAF),
                outlineVariant = Color(0xFFCFDAEB), error = Color(0xFFB72B3B),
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
