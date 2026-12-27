package com.yajana.odu.data

import androidx.compose.ui.graphics.Color
import com.yajana.odu.ui.theme.HeroLight
import com.yajana.odu.ui.theme.ReaderPaperDark
import com.yajana.odu.ui.theme.ReaderPaperLight
import com.yajana.odu.ui.theme.ReaderPaperSepia
import com.yajana.odu.ui.theme.ReaderTextDark
import com.yajana.odu.ui.theme.ShelfBackgroundLight
import com.yajana.odu.ui.theme.readerPalette
import com.yajana.odu.ui.theme.shelfPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemeTest {
    @Test
    fun systemIsTheDefaultForANewInstall() {
        assertEquals(ReaderTheme.System, ReadingSettings().theme)
    }

    @Test
    fun systemFollowsThePlatformAndExplicitChoicesStay() {
        assertEquals(ReaderTheme.Dark, resolveReaderTheme(ReaderTheme.System, true))
        assertEquals(ReaderTheme.Light, resolveReaderTheme(ReaderTheme.System, false))
        assertEquals(ReaderTheme.Light, resolveReaderTheme(ReaderTheme.Light, true))
        assertEquals(ReaderTheme.Dark, resolveReaderTheme(ReaderTheme.Dark, false))
        assertEquals(ReaderTheme.Sepia, resolveReaderTheme(ReaderTheme.Sepia, true))
    }

    @Test
    fun libraryAndReaderKeepSeparateLightPalettes() {
        assertEquals(Color(0xFFF4F1EA), ShelfBackgroundLight)
        assertEquals(Color(0xFF2F4434), HeroLight)
        assertEquals(Color(0xFFFAF8F4), ReaderPaperLight)
        assertEquals(Color(0xFFF4ECD8), ReaderPaperSepia)
        assertEquals(Color(0xFF121416), ReaderPaperDark)
        assertEquals(Color(0xFFDDD8CC), ReaderTextDark)
        assertEquals(ShelfBackgroundLight, shelfPalette(ReaderTheme.Light).background)
        assertEquals(ReaderPaperLight, readerPalette(ReaderTheme.Light).canvas)
        assertNotEquals(shelfPalette(ReaderTheme.Light).background, readerPalette(ReaderTheme.Light).canvas)
        assertEquals(ReaderPaperDark, readerPalette(resolveReaderTheme(ReaderTheme.System, true)).canvas)
        assertEquals(ReaderPaperLight, readerPalette(resolveReaderTheme(ReaderTheme.System, false)).canvas)
    }
}
