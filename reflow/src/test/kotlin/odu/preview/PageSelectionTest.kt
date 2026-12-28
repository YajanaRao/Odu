package odu.preview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class PageSelectionTest {
    @Test
    fun defaultsToEveryPage() {
        assertEquals(listOf(0, 1, 2), parsePageSelection(null, 3))
    }

    @Test
    fun readsRangesAndLists() {
        assertEquals(listOf(0, 1, 2, 3), parsePageSelection("1-4", 16))
        assertEquals(listOf(0, 2), parsePageSelection("1,3", 4))
        assertEquals(listOf(1, 2, 3), parsePageSelection("4-2", 8))
    }

    @Test
    fun rejectsEmptySelections() {
        assertFails { parsePageSelection("9-10", 4) }
        assertFails { parsePageSelection("0", 4) }
    }
}
