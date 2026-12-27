package com.yajana.odu.ui.reader

import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflowPaneTest {
    @Test
    fun scalesFiguresFromThePageWidthAndFallsBackWhenItIsMissing() {
        val cover = ReadingBlock(
            text = "",
            style = BlockStyle.Image,
            pageIndex = 0,
            left = 0f,
            right = 382f,
            pageWidth = 382f,
        )
        val logo = cover.copy(left = 40f, right = 88f)
        val missing = cover.copy(pageWidth = 0f)

        assertEquals(1f, figureWidthFraction(cover), 0.001f)
        assertEquals(48f / 382f, figureWidthFraction(logo), 0.001f)
        assertEquals(1f, figureWidthFraction(missing), 0.001f)
    }

    @Test
    fun treatsOnlyFullPageRegionsAsCards() {
        val card = ReadingBlock(
            text = "cover",
            style = BlockStyle.Region,
            pageIndex = 0,
            left = 0f,
            top = 0f,
            right = 382f,
            bottom = 576f,
            pageWidth = 382f,
            pageHeight = 576f,
        )
        val chart = card.copy(left = 40f, top = 160f, right = 340f, bottom = 320f)

        assertTrue(pageCardBlock(card))
        assertFalse(pageCardBlock(chart))
    }
}
