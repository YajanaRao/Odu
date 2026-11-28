package com.yajana.odu.pdf

import com.yajana.odu.data.Library
import java.io.File
import odu.reflow.BlockStyle
import odu.reflow.ReadingBlock
import org.json.JSONArray
import org.json.JSONObject

class ReflowCache(private val library: Library) {
    fun read(id: String, file: File): List<ReadingBlock>? {
        val cache = library.reflowFile(id)
        if (!cache.exists()) return null
        return runCatching {
            val json = JSONObject(cache.readText())
            if (json.getLong("length") != file.length() || json.getLong("modified") != file.lastModified()) {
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
                    .put("level", block.level),
            )
        }
        val json = JSONObject()
            .put("length", file.length())
            .put("modified", file.lastModified())
            .put("blocks", array)
        val cache = library.reflowFile(id)
        cache.parentFile?.mkdirs()
        cache.writeText(json.toString())
    }
}
