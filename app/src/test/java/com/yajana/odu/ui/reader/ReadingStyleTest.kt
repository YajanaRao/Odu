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
        assertEquals(1.32f, HeadingScale)
        assertEquals(1.12f, SubheadingScale)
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

    @Test
    fun fontSteppersMoveByTenthsAndStopAtTheEnds() {
        assertEquals(1.1f, stepScale(1.0f, 0.1f), 0.0001f)
        assertEquals(0.9f, stepScale(1.0f, -0.1f), 0.0001f)
        assertEquals(0.8f, stepScale(0.8f, -0.1f), 0.0001f)
        assertEquals(1.6f, stepScale(1.6f, 0.1f), 0.0001f)
    }
}
