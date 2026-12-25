package com.tekindev.telkit

import com.tekindev.telkit.data.update.VersionComparator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {
    @Test
    fun detectsNewerVersions() {
        assertTrue(VersionComparator.isNewer("0.1.2", "0.1.1"))
        assertTrue(VersionComparator.isNewer("v0.2.0", "0.1.9"))
        assertTrue(VersionComparator.isNewer("1.0.0", "0.9.9"))
        assertTrue(VersionComparator.isNewer("v1.0.1", "1.0"))
    }

    @Test
    fun returnsFalseForEqualOrOlderVersions() {
        assertFalse(VersionComparator.isNewer("0.1.1", "0.1.1"))
        assertFalse(VersionComparator.isNewer("v0.1.1", "0.1.1"))
        assertFalse(VersionComparator.isNewer("0.1.0", "0.1.1"))
        assertFalse(VersionComparator.isNewer("0.1.1", "v0.1.2"))
    }
}
