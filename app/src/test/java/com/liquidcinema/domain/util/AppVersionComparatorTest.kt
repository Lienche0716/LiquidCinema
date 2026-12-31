package com.liquidcinema.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionComparatorTest {

    @Test
    fun detectsNewerMinorAndPatchVersions() {
        assertTrue(AppVersionComparator.isNewer("v0.2.0", "0.1.0"))
        assertTrue(AppVersionComparator.isNewer("v0.2.0", "0.1.0-debug"))
        assertTrue(AppVersionComparator.isNewer("V0.10.0", "0.2.0"))
        assertTrue(AppVersionComparator.isNewer("v1.0.0", "0.9.9"))
        assertTrue(AppVersionComparator.isNewer("0.2.1", "0.2.0"))
        assertTrue(AppVersionComparator.isNewer("v0.2.0.1", "0.2.0"))
    }

    @Test
    fun treatsEqualOrOlderVersionsAsNotNewer() {
        assertFalse(AppVersionComparator.isNewer("v0.2.0", "0.2.0"))
        assertFalse(AppVersionComparator.isNewer("v0.2.0", "0.2.0-debug"))
        assertFalse(AppVersionComparator.isNewer("v0.1.9", "0.2.0"))
        assertFalse(AppVersionComparator.isNewer("0.1.0", "0.2.0"))
        assertFalse(AppVersionComparator.isNewer("invalid", "0.2.0"))
        assertFalse(AppVersionComparator.isNewer("", "0.2.0"))
    }

    @Test
    fun normalizesPrefixesAndBuildSuffixes() {
        assertEquals("0.2.0", AppVersionComparator.normalize("v0.2.0-debug"))
        assertEquals(listOf(1, 2, 3), AppVersionComparator.parseParts("V1.2.3+45"))
    }
}
