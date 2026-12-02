package com.yajana.odu.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {
    @Test
    fun tagAndPlainVersionAreTheSameRelease() {
        assertEquals(SemanticVersion(1, 2, 3), SemanticVersion.parse("v1.2.3"))
        assertEquals(SemanticVersion.parse("1.2.3"), SemanticVersion.parse("V1.2.3"))
    }

    @Test
    fun newerTagsSortAfterTheInstalledVersion() {
        assertTrue(isNewerRelease("v1.2.3", "1.2.2"))
        assertTrue(isNewerRelease("v1.3.0", "1.2.9"))
        assertTrue(isNewerRelease("v2.0.0", "1.9.9"))
        assertFalse(isNewerRelease("v1.2.3", "1.2.3"))
        assertFalse(isNewerRelease("v1.0.0", "1.2.3"))
    }

    @Test
    fun incompleteOrDecoratedTagsAreIgnored() {
        assertNull(SemanticVersion.parse(""))
        assertNull(SemanticVersion.parse("1.2"))
        assertNull(SemanticVersion.parse("v1.2.3-beta"))
        assertFalse(isNewerRelease("latest", "1.0.0"))
        assertFalse(isNewerRelease("v1.2.3", "dev"))
    }

    @Test
    fun versionCodeRisesWithTheReleaseFormula() {
        val versions = listOf("1.0.0", "1.0.1", "1.2.3", "1.2.10", "1.10.0", "1.99.99", "2.0.0")
        val codes = versions.map { SemanticVersion.parse(it)!!.versionCode() }
        assertEquals(listOf(10000, 10001, 10203, 10210, 11000, 19999, 20000), codes)
        assertTrue(codes.zipWithNext().all { (earlier, later) -> earlier < later })
    }
}
