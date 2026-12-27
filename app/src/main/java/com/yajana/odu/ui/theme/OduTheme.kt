package com.yajana.odu.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.data.resolveReaderTheme

val ShelfBackgroundLight = Color(0xFFF4F1EA)
val ShelfOnBackgroundLight = Color(0xFF1D211C)
val ShelfMutedLight = Color(0xFF5F645B)
val ShelfCardLight = Color(0xFFFBF9F4)
val ShelfTonalLight = Color(0xFFDFE6D8)
val ShelfOnTonalLight = Color(0xFF23301F)
val ShelfAccentLight = Color(0xFF3F5A45)
val ShelfOnAccentLight = Color(0xFFF4F7F1)
val HeroLight = Color(0xFF2F4434)
val OnHeroLight = Color(0xFFF1F4EC)
val LogoTile = Color(0xFF1F3A4D)

val ShelfBackgroundDark = Color(0xFF121513)
val ShelfOnBackgroundDark = Color(0xFFE3E6DF)
val ShelfMutedDark = Color(0xFFA6ACA2)
val ShelfCardDark = Color(0xFF1A1E1B)
val ShelfTonalDark = Color(0xFF2A342B)
val ShelfOnTonalDark = Color(0xFFD9E6D4)
val ShelfAccentDark = Color(0xFFB9D0B4)
val ShelfOnAccentDark = Color(0xFF14201A)
val HeroDark = Color(0xFF26352A)
val OnHeroDark = Color(0xFFE6EEE2)

val ShelfBackgroundSepia = Color(0xFFF1E7D0)
val ShelfOnBackgroundSepia = Color(0xFF3A2E20)
val ShelfMutedSepia = Color(0xFF6F5D45)
val ShelfCardSepia = Color(0xFFF8F0DE)
val ShelfTonalSepia = Color(0xFFE8D6B0)
val ShelfOnTonalSepia = Color(0xFF3A2E20)
val ShelfAccentSepia = Color(0xFF6B4F32)
val ShelfOnAccentSepia = Color(0xFFFFF8EE)
val HeroSepia = Color(0xFF5A4329)
val OnHeroSepia = Color(0xFFFBF3E2)

val ReaderPaperLight = Color(0xFFFAF8F4)
val ReaderTextLight = Color(0xFF1F1C18)
val ReaderMutedLight = Color(0xFF6F675C)
val ReaderAccentLight = Color(0xFF3F5A45)
val ReaderBarLight = Color(0xFFFFFDFA)
val ReaderSoftLight = Color(0xFFEEE9DF)
val ReaderTonalLight = Color(0xFFE1E8DB)
val ReaderOnTonalLight = Color(0xFF23301F)

val ReaderPaperSepia = Color(0xFFF4ECD8)
val ReaderTextSepia = Color(0xFF3B2F23)
val ReaderMutedSepia = Color(0xFF75624A)
val ReaderAccentSepia = Color(0xFF6B4F32)
val ReaderBarSepia = Color(0xFFFAF3E2)
val ReaderSoftSepia = Color(0xFFE9DCBF)
val ReaderTonalSepia = Color(0xFFE8D6B0)
val ReaderOnTonalSepia = Color(0xFF3A2E20)

val ReaderPaperDark = Color(0xFF121416)
val ReaderTextDark = Color(0xFFDDD8CC)
val ReaderMutedDark = Color(0xFFA39E92)
val ReaderAccentDark = Color(0xFFB9CDB2)
val ReaderBarDark = Color(0xFF1B1E21)
val ReaderSoftDark = Color(0xFF23262A)
val ReaderTonalDark = Color(0xFF2A332C)
val ReaderOnTonalDark = Color(0xFFD6E3D1)

data class ShelfPalette(
    val background: Color,
    val onBackground: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val card: Color,
    val tonal: Color,
    val onTonal: Color,
    val hero: Color,
    val onHero: Color,
)

data class ReaderPalette(
    val canvas: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val accent: Color,
    val track: Color,
    val bar: Color,
    val sheet: Color,
    val soft: Color,
    val tonal: Color,
    val onTonal: Color,
)

val LocalShelfPalette = staticCompositionLocalOf { shelfPalette(ReaderTheme.Light) }
val LocalReaderPalette = staticCompositionLocalOf { readerPalette(ReaderTheme.Light) }

fun shelfPalette(resolved: ReaderTheme): ShelfPalette = when (resolved) {
    ReaderTheme.Dark -> ShelfPalette(
        background = ShelfBackgroundDark,
        onBackground = ShelfOnBackgroundDark,
        muted = ShelfMutedDark,
        line = ShelfOnBackgroundDark.copy(alpha = 0.12f),
        accent = ShelfAccentDark,
        onAccent = ShelfOnAccentDark,
        card = ShelfCardDark,
        tonal = ShelfTonalDark,
        onTonal = ShelfOnTonalDark,
        hero = HeroDark,
        onHero = OnHeroDark,
    )
    ReaderTheme.Sepia -> ShelfPalette(
        background = ShelfBackgroundSepia,
        onBackground = ShelfOnBackgroundSepia,
        muted = ShelfMutedSepia,
        line = ShelfOnBackgroundSepia.copy(alpha = 0.12f),
        accent = ShelfAccentSepia,
        onAccent = ShelfOnAccentSepia,
        card = ShelfCardSepia,
        tonal = ShelfTonalSepia,
        onTonal = ShelfOnTonalSepia,
        hero = HeroSepia,
        onHero = OnHeroSepia,
    )
    ReaderTheme.Light, ReaderTheme.System -> ShelfPalette(
        background = ShelfBackgroundLight,
        onBackground = ShelfOnBackgroundLight,
        muted = ShelfMutedLight,
        line = ShelfOnBackgroundLight.copy(alpha = 0.10f),
        accent = ShelfAccentLight,
        onAccent = ShelfOnAccentLight,
        card = ShelfCardLight,
        tonal = ShelfTonalLight,
        onTonal = ShelfOnTonalLight,
        hero = HeroLight,
        onHero = OnHeroLight,
    )
}

fun readerPalette(resolved: ReaderTheme): ReaderPalette = when (resolved) {
    ReaderTheme.Dark -> ReaderPalette(
        canvas = ReaderPaperDark,
        text = ReaderTextDark,
        muted = ReaderMutedDark,
        line = ReaderTextDark.copy(alpha = 0.12f),
        accent = ReaderAccentDark,
        track = ReaderTextDark.copy(alpha = 0.18f),
        bar = ReaderBarDark,
        sheet = ReaderBarDark,
        soft = ReaderSoftDark,
        tonal = ReaderTonalDark,
        onTonal = ReaderOnTonalDark,
    )
    ReaderTheme.Sepia -> ReaderPalette(
        canvas = ReaderPaperSepia,
        text = ReaderTextSepia,
        muted = ReaderMutedSepia,
        line = ReaderTextSepia.copy(alpha = 0.13f),
        accent = ReaderAccentSepia,
        track = ReaderTextSepia.copy(alpha = 0.17f),
        bar = ReaderBarSepia,
        sheet = ReaderBarSepia,
        soft = ReaderSoftSepia,
        tonal = ReaderTonalSepia,
        onTonal = ReaderOnTonalSepia,
    )
    ReaderTheme.Light, ReaderTheme.System -> ReaderPalette(
        canvas = ReaderPaperLight,
        text = ReaderTextLight,
        muted = ReaderMutedLight,
        line = ReaderTextLight.copy(alpha = 0.11f),
        accent = ReaderAccentLight,
        track = ReaderTextLight.copy(alpha = 0.15f),
        bar = ReaderBarLight,
        sheet = ReaderBarLight,
        soft = ReaderSoftLight,
        tonal = ReaderTonalLight,
        onTonal = ReaderOnTonalLight,
    )
}

private fun shelfScheme(palette: ShelfPalette, dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        background = palette.background,
        onBackground = palette.onBackground,
        surface = palette.background,
        onSurface = palette.onBackground,
        surfaceVariant = palette.tonal,
        onSurfaceVariant = palette.muted,
        surfaceContainer = palette.card,
        surfaceContainerHigh = palette.card,
        outlineVariant = palette.line,
        inverseSurface = palette.onBackground,
        inverseOnSurface = palette.background,
        inversePrimary = Color(0xFFCFE0C9),
        secondaryContainer = palette.tonal,
        onSecondaryContainer = palette.onTonal,
    )
} else {
    lightColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        background = palette.background,
        onBackground = palette.onBackground,
        surface = palette.background,
        onSurface = palette.onBackground,
        surfaceVariant = palette.tonal,
        onSurfaceVariant = palette.muted,
        surfaceContainer = palette.card,
        surfaceContainerHigh = palette.card,
        outlineVariant = palette.line,
        inverseSurface = palette.onBackground,
        inverseOnSurface = palette.background,
        inversePrimary = Color(0xFFCFE0C9),
        secondaryContainer = palette.tonal,
        onSecondaryContainer = palette.onTonal,
    )
}

private fun readerScheme(palette: ReaderPalette, dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = palette.accent,
        onPrimary = Color(0xFF14201A),
        background = palette.canvas,
        onBackground = palette.text,
        surface = palette.canvas,
        onSurface = palette.text,
        surfaceVariant = palette.soft,
        onSurfaceVariant = palette.muted,
        surfaceContainer = palette.soft,
        surfaceContainerHigh = palette.sheet,
        outlineVariant = palette.line,
        secondaryContainer = palette.tonal,
        onSecondaryContainer = palette.onTonal,
    )
} else {
    lightColorScheme(
        primary = palette.accent,
        onPrimary = Color(0xFFF7FAF5),
        background = palette.canvas,
        onBackground = palette.text,
        surface = palette.canvas,
        onSurface = palette.text,
        surfaceVariant = palette.soft,
        onSurfaceVariant = palette.muted,
        surfaceContainer = palette.soft,
        surfaceContainerHigh = palette.sheet,
        outlineVariant = palette.line,
        secondaryContainer = palette.tonal,
        onSecondaryContainer = palette.onTonal,
    )
}

@Composable
fun OduTheme(theme: ReaderTheme, content: @Composable () -> Unit) {
    val resolved = resolveReaderTheme(theme, isSystemInDarkTheme())
    val palette = shelfPalette(resolved)
    ApplySystemBars(resolved)
    CompositionLocalProvider(LocalShelfPalette provides palette) {
        MaterialTheme(
            colorScheme = shelfScheme(palette, dark = resolved == ReaderTheme.Dark),
            content = content,
        )
    }
}

@Composable
fun OduReaderTheme(theme: ReaderTheme, content: @Composable () -> Unit) {
    val resolved = resolveReaderTheme(theme, isSystemInDarkTheme())
    val palette = readerPalette(resolved)
    ApplySystemBars(resolved)
    CompositionLocalProvider(LocalReaderPalette provides palette) {
        MaterialTheme(
            colorScheme = readerScheme(palette, dark = resolved == ReaderTheme.Dark),
            content = content,
        )
    }
}

@Composable
private fun ApplySystemBars(resolved: ReaderTheme) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val lightBars = resolved != ReaderTheme.Dark
    val activity = view.context as? Activity ?: return
    SideEffect {
        WindowCompat.getInsetsController(activity.window, view).apply {
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = lightBars
        }
    }
}
