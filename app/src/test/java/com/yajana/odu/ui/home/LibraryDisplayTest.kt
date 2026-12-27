package com.yajana.odu.ui.home

import com.yajana.odu.data.DocumentRecord
import com.yajana.odu.data.ViewMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class LibraryDisplayTest {
    @Test
    fun underscoresBecomeSpacesWithoutChangingTheStoredTitle() {
        val stored = "ACRYSIL_21102026165530_Earning_call__merged"
        assertEquals("ACRYSIL 21102026165530 Earning call merged", displayTitle(stored))
        assertEquals(stored, "ACRYSIL_21102026165530_Earning_call__merged")
        assertEquals("Q", displayTitle("Q"))
    }

    @Test
    fun coverTitleDropsATrailingPdfSuffix() {
        assertEquals("Annual report", coverTitle("Annual_report.pdf"))
    }

    @Test
    fun openingInAModeKeepsTheSavedPlace() {
        val record = DocumentRecord(
            id = "doc",
            title = "Notes",
            sourceLabel = "File",
            openedAt = 1L,
            pageIndex = 4,
            blockIndex = 9,
            pageCount = 12,
            viewMode = ViewMode.Reflow,
        )
        val place = openPlace(record, ViewMode.Page)
        assertEquals("doc", place.id)
        assertEquals(4, place.pageIndex)
        assertEquals(9, place.blockIndex)
        assertEquals(12, place.pageCount)
        assertEquals(ViewMode.Page, place.viewMode)
        assertEquals(ViewMode.Reflow, record.viewMode)
    }

    @Test
    fun undoKeepsThePendingDocumentAndASecondRemovalReplacesIt() {
        val first = DocumentRecord("a", "A", "File", 2L)
        val second = DocumentRecord("b", "B", "File", 1L)
        val removal = DeferredRemoval<DocumentRecord> { it.id }

        assertNull(removal.request(first))
        assertSame(first, removal.pending)

        assertSame(first, removal.undo())
        assertNull(removal.pending)

        removal.request(first)
        val replaced = removal.request(second)
        assertSame(first, replaced)
        assertSame(second, removal.pending)

        assertSame(second, removal.takeIf("b"))
        assertNull(removal.pending)
        assertNull(removal.takeIf("b"))
    }
}
