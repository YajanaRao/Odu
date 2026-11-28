package com.yajana.odu.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingStyleTest {
    @Test
    fun lineMeasureSitsBetweenSixtyAndSeventyFiveCharacters() {
        val characters = MeasureEm / 0.5f
        assertTrue(characters in 60f..75f)
    }

    @Test
    fun headingsStayCloseToTheBody() {
        assertTrue(HeadingScale < 1.35f)
        assertTrue(SubheadingScale < HeadingScale)
    }

    @Test
    fun progressRunsFromTheStartOfTheBookToTheEnd() {
        assertEquals(0, readingPercent(0, 8))
        assertEquals(100, readingPercent(7, 8))
        assertEquals(100, readingPercent(0, 1))
        assertEquals(0, readingPercent(0, 0))
    }
}
