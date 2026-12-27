package com.yajana.odu.ui.home

import com.yajana.odu.data.DocumentRecord
import com.yajana.odu.data.ViewMode

fun displayTitle(title: String): String = title.replace(Regex("_+"), " ").trim()

fun coverTitle(title: String): String = displayTitle(title).replace(Regex("(?i)\\.pdf$"), "")

data class OpenPlace(
    val id: String,
    val pageIndex: Int,
    val blockIndex: Int,
    val viewMode: ViewMode,
    val pageCount: Int,
)

fun openPlace(record: DocumentRecord, viewMode: ViewMode): OpenPlace = OpenPlace(
    id = record.id,
    pageIndex = record.pageIndex,
    blockIndex = record.blockIndex,
    viewMode = viewMode,
    pageCount = record.pageCount,
)

class DeferredRemoval<T>(private val idOf: (T) -> String) {
    var pending: T? = null
        private set

    fun request(item: T): T? {
        val previous = pending
        pending = item
        return previous?.takeIf { idOf(it) != idOf(item) }
    }

    fun undo(): T? {
        val current = pending
        pending = null
        return current
    }

    fun take(): T? {
        val current = pending
        pending = null
        return current
    }

    fun takeIf(id: String): T? {
        val current = pending ?: return null
        if (idOf(current) != id) return null
        pending = null
        return current
    }
}
