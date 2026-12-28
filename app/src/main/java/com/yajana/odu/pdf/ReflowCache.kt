package com.yajana.odu.pdf

import com.yajana.odu.data.Library
import java.io.File
import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock
import odu.reflow.TextLink
import org.json.JSONArray
import org.json.JSONObject

class ReflowCache(private val library: Library) {
    fun read(id: String, file: File): List<ReadingBlock>? {
        val cache = library.reflowFile(id)
        if (!cache.exists()) return null
        return runCatching {
            val json = JSONObject(cache.readText())
            if (!cacheCurrent(json, file.length(), file.lastModified())) {
                return null
            }
            val blocks = json.getJSONArray("blocks")
            buildList {
                for (index in 0 until blocks.length()) {
                    val block = blocks.getJSONObject(index)
                    add(
                        ReadingBlock(
                            text = block.getString("text"),
                            style = BlockStyle.valueOf(block.getString("style")),
                            pageIndex = block.getInt("page"),
                            level = block.optInt("level"),
                            links = readLinks(block.optJSONArray("links")),
                            imageKey = block.optString("imageKey").ifBlank { null },
                            alt = block.optString("alt").ifBlank { null },
                            left = block.optDouble("left").toFloat(),
                            top = block.optDouble("top").toFloat(),
                            right = block.optDouble("right").toFloat(),
                            bottom = block.optDouble("bottom").toFloat(),
                            pageWidth = block.optDouble("pageWidth").toFloat(),
                            pageHeight = block.optDouble("pageHeight").toFloat(),
                        ),
                    )
                }
            }
        }.getOrNull()
    }

    fun write(id: String, file: File, blocks: List<ReadingBlock>) {
        val array = JSONArray()
        blocks.forEach { block ->
            array.put(
                JSONObject()
                    .put("text", block.text)
                    .put("style", block.style.name)
                    .put("page", block.pageIndex)
                    .put("level", block.level)
                    .put("imageKey", block.imageKey)
                    .put("alt", block.alt)
                    .put("left", block.left.toDouble())
                    .put("top", block.top.toDouble())
                    .put("right", block.right.toDouble())
                    .put("bottom", block.bottom.toDouble())
                    .put("pageWidth", block.pageWidth.toDouble())
                    .put("pageHeight", block.pageHeight.toDouble())
                    .put("links", JSONArray().apply {
                        block.links.forEach { link ->
                            put(
                                JSONObject()
                                    .put("start", link.start)
                                    .put("end", link.end)
                                    .put("uri", link.uri)
                                    .put("targetPage", link.targetPage ?: -1),
                            )
                        }
                    }),
            )
        }
        val json = JSONObject()
            .put("version", REFLOW_CACHE_VERSION)
            .put("length", file.length())
            .put("modified", file.lastModified())
            .put("blocks", array)
        val cache = library.reflowFile(id)
        cache.parentFile?.mkdirs()
        cache.writeText(json.toString())
    }

    private fun readLinks(array: JSONArray?): List<TextLink> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val link = array.getJSONObject(index)
                val target = link.optInt("targetPage", -1)
                add(
                    TextLink(
                        start = link.optInt("start"),
                        end = link.optInt("end"),
                        uri = link.optString("uri").ifBlank { null },
                        targetPage = target.takeIf { it >= 0 },
                    ),
                )
            }
        }
    }
}

internal const val REFLOW_CACHE_VERSION = 4

internal fun cacheCurrent(json: JSONObject, length: Long, modified: Long): Boolean {
    if (json.optInt("version", 0) != REFLOW_CACHE_VERSION) return false
    return json.optLong("length") == length && json.optLong("modified") == modified
}
