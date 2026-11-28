package com.yajana.odu.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.data.resolveReaderTheme

private val Ink = Color(0xFF1F3A4D)
private val Paper = Color(0xFFF7F5F2)
private val InkText = Color(0xFF1C1B19)

private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Paper,
    background = Paper,
    onBackground = InkText,
    surface = Paper,
    onSurface = InkText,
    surfaceVariant = Color(0xFFE6E0D6),
    onSurfaceVariant = Color(0xFF5C564E),
)

private val SepiaColors = lightColorScheme(
    primary = Color(0xFF6B4F32),
    onPrimary = Color(0xFFFFF8EE),
    background = Color(0xFFF4ECD8),
    onBackground = Color(0xFF3E3226),
    surface = Color(0xFFF4ECD8),
    onSurface = Color(0xFF3E3226),
    surfaceVariant = Color(0xFFE4D7BC),
    onSurfaceVariant = Color(0xFF6E5B45),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFD5E4EE),
    onPrimary = Ink,
    background = Color(0xFF121416),
    onBackground = Color(0xFFE6E1D8),
    surface = Color(0xFF121416),
    onSurface = Color(0xFFE6E1D8),
    surfaceVariant = Color(0xFF2A2E32),
    onSurfaceVariant = Color(0xFFC8C2B8),
)

@Composable
fun OduTheme(theme: ReaderTheme, content: @Composable () -> Unit) {
    val resolved = resolveReaderTheme(theme, isSystemInDarkTheme())
    val colors = when (resolved) {
        ReaderTheme.Light, ReaderTheme.System -> LightColors
        ReaderTheme.Sepia -> SepiaColors
        ReaderTheme.Dark -> DarkColors
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        val lightBars = resolved != ReaderTheme.Dark
        val activity = view.context as? Activity
        if (activity != null) {
            SideEffect {
                WindowCompat.getInsetsController(activity.window, view).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
        }
    }
    MaterialTheme(colorScheme = colors, content = content)
}
