package com.yajana.odu.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestReleaseTest {
    @Test
    fun prefersTheStableApkName() {
        val parsed = parseLatestRelease(
            """
            {
              "tag_name": "v1.2.3",
              "body": "Fixes a crash on the last page.",
              "assets": [
                {"name": "extra.apk", "browser_download_url": "https://example.test/extra.apk"},
                {"name": "odu-1.2.3.apk", "browser_download_url": "https://github.com/YajanaRao/Odu/releases/download/v1.2.3/odu-1.2.3.apk"}
              ]
            }
            """.trimIndent(),
        )
        val release = parsed as ReleaseFetch.Release
        assertEquals("v1.2.3", release.tagName)
        assertEquals("odu-1.2.3.apk", release.apkName)
        assertEquals("Fixes a crash on the last page.", release.notes)
        assertTrue(release.apkUrl.endsWith("/odu-1.2.3.apk"))
    }

    @Test
    fun releaseWithoutAnApkIsReported() {
        val parsed = parseLatestRelease(
            """
            {"tag_name": "v1.2.3", "body": "", "assets": [{"name": "notes.txt", "browser_download_url": "https://example.test/notes.txt"}]}
            """.trimIndent(),
        )
        assertEquals(ReleaseFetch.NoApk, parsed)
    }

    @Test
    fun malformedJsonIsUnreadable() {
        assertEquals(ReleaseFetch.Unreadable, parseLatestRelease("not-json"))
        assertEquals(ReleaseFetch.Unreadable, parseLatestRelease("""{"body": "no tag"}"""))
    }
}
