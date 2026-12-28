package com.yajana.odu.pdf

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReflowCacheTest {
    @Test
    fun rejectsCachesFromAnOlderAlgorithmVersion() {
        val stale = JSONObject()
            .put("length", 1200L)
            .put("modified", 44L)
            .put("blocks", org.json.JSONArray())
        val previous = JSONObject(stale.toString()).put("version", 1)
        val outdated = JSONObject(stale.toString()).put("version", 2)
        val previousAlgorithm = JSONObject(stale.toString()).put("version", 3)
        val current = JSONObject(stale.toString()).put("version", REFLOW_CACHE_VERSION)

        assertFalse(cacheCurrent(stale, 1200L, 44L))
        assertFalse(cacheCurrent(previous, 1200L, 44L))
        assertFalse(cacheCurrent(outdated, 1200L, 44L))
        assertFalse(cacheCurrent(previousAlgorithm, 1200L, 44L))
        assertTrue(cacheCurrent(current, 1200L, 44L))
        assertFalse(cacheCurrent(current, 1201L, 44L))
    }
}
