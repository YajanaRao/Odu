package com.yajana.odu.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

enum class ReaderTheme {
    System,
    Light,
    Dark,
    Sepia,
}

fun resolveReaderTheme(choice: ReaderTheme, systemDark: Boolean): ReaderTheme {
    return when (choice) {
        ReaderTheme.System -> if (systemDark) ReaderTheme.Dark else ReaderTheme.Light
        ReaderTheme.Light, ReaderTheme.Dark, ReaderTheme.Sepia -> choice
    }
}

enum class ViewMode {
    Reflow,
    Page,
}

enum class PageMargin {
    Narrow,
    Medium,
    Wide,
}

enum class LineSpacing {
    Tight,
    Medium,
    Loose,
}

val FontScaleRange = 0.8f..1.6f

data class DocumentRecord(
    val id: String,
    val title: String,
    val sourceLabel: String,
    val openedAt: Long,
    val pageIndex: Int = 0,
    val blockIndex: Int = 0,
    val pageCount: Int = 0,
    val viewMode: ViewMode = ViewMode.Reflow,
)

data class ReadingSettings(
    val theme: ReaderTheme = ReaderTheme.System,
    val fontScale: Float = 1f,
    val margin: PageMargin = PageMargin.Medium,
    val lineSpacing: LineSpacing = LineSpacing.Medium,
)

private val Context.oduStore by preferencesDataStore(name = "odu")

class Library(context: Context) {
    private val app = context.applicationContext
    private val store = app.oduStore
    private val pdfDir = File(app.filesDir, "pdfs").apply { mkdirs() }
    private val reflowDir = File(app.filesDir, "reflow").apply { mkdirs() }
    private val imageDir = File(app.filesDir, "images").apply { mkdirs() }

    val documents: Flow<List<DocumentRecord>> = store.data.map { prefs ->
        decodeDocuments(prefs[DOCUMENTS]).sortedByDescending { it.openedAt }
    }

    val settings: Flow<ReadingSettings> = store.data.map { prefs ->
        ReadingSettings(
            theme = prefs[THEME]?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() } ?: ReaderTheme.System,
            fontScale = (prefs[FONT_SCALE] ?: 1f).coerceIn(FontScaleRange),
            margin = prefs[MARGIN]?.let { runCatching { PageMargin.valueOf(it) }.getOrNull() } ?: PageMargin.Medium,
            lineSpacing = prefs[LINE_SPACING]?.let { runCatching { LineSpacing.valueOf(it) }.getOrNull() }
                ?: LineSpacing.Medium,
        )
    }

    fun pdfFile(id: String): File = File(pdfDir, "$id.pdf")

    fun reflowFile(id: String): File = File(reflowDir, "$id.json")

    fun imageFile(id: String, key: String): File {
        val safe = key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(File(imageDir, id).apply { mkdirs() }, "$safe.png")
    }

    fun imageFiles(id: String): List<File> {
        return File(imageDir, id).listFiles { file -> file.extension == "png" }?.toList().orEmpty()
    }

    suspend fun find(id: String): DocumentRecord? = documents.first().find { it.id == id }

    suspend fun upsert(record: DocumentRecord) {
        store.edit { prefs ->
            val updated = decodeDocuments(prefs[DOCUMENTS]).filterNot { it.id == record.id } + record
            prefs[DOCUMENTS] = encodeDocuments(updated)
        }
    }

    suspend fun updatePlace(id: String, pageIndex: Int, blockIndex: Int, viewMode: ViewMode, pageCount: Int? = null) {
        store.edit { prefs ->
            val updated = decodeDocuments(prefs[DOCUMENTS]).map { record ->
                if (record.id != id) {
                    record
                } else {
                    record.copy(
                        pageIndex = pageIndex,
                        blockIndex = blockIndex,
                        viewMode = viewMode,
                        pageCount = pageCount ?: record.pageCount,
                    )
                }
            }
            prefs[DOCUMENTS] = encodeDocuments(updated)
        }
    }

    suspend fun remove(id: String) {
        pdfFile(id).delete()
        reflowFile(id).delete()
        File(imageDir, id).deleteRecursively()
        store.edit { prefs ->
            val updated = decodeDocuments(prefs[DOCUMENTS]).filterNot { it.id == id }
            prefs[DOCUMENTS] = encodeDocuments(updated)
        }
    }

    suspend fun setTheme(theme: ReaderTheme) {
        store.edit { prefs -> prefs[THEME] = theme.name }
    }

    suspend fun setFontScale(scale: Float) {
        store.edit { prefs -> prefs[FONT_SCALE] = scale.coerceIn(FontScaleRange) }
    }

    suspend fun setMargin(margin: PageMargin) {
        store.edit { prefs -> prefs[MARGIN] = margin.name }
    }

    suspend fun setLineSpacing(spacing: LineSpacing) {
        store.edit { prefs -> prefs[LINE_SPACING] = spacing.name }
    }

    private fun decodeDocuments(raw: String?): List<DocumentRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (index in 0 until array.length()) {
                add(array.getJSONObject(index).toRecord())
            }
        }
    }

    private fun encodeDocuments(records: List<DocumentRecord>): String {
        val array = JSONArray()
        records.forEach { array.put(it.toJson()) }
        return array.toString()
    }

    private fun DocumentRecord.toJson(): JSONObject {
        return JSONObject()
            .put("id", id)
            .put("title", title)
            .put("sourceLabel", sourceLabel)
            .put("openedAt", openedAt)
            .put("pageIndex", pageIndex)
            .put("blockIndex", blockIndex)
            .put("pageCount", pageCount)
            .put("viewMode", viewMode.name)
    }

    private fun JSONObject.toRecord(): DocumentRecord {
        return DocumentRecord(
            id = getString("id"),
            title = optString("title", "Untitled"),
            sourceLabel = optString("sourceLabel"),
            openedAt = optLong("openedAt"),
            pageIndex = optInt("pageIndex"),
            blockIndex = optInt("blockIndex"),
            pageCount = optInt("pageCount"),
            viewMode = runCatching { ViewMode.valueOf(optString("viewMode", ViewMode.Reflow.name)) }
                .getOrDefault(ViewMode.Reflow),
        )
    }

    private companion object {
        val DOCUMENTS = stringPreferencesKey("documents")
        val THEME = stringPreferencesKey("theme")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val MARGIN = stringPreferencesKey("margin")
        val LINE_SPACING = stringPreferencesKey("line_spacing")
    }
}
