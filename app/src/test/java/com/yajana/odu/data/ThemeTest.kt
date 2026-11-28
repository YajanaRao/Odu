package com.yajana.odu.data

import org.junit.Assert.assertEquals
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
}
