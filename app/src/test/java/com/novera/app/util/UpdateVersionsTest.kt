package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tes JVM murni untuk logika versi pembaruan (tanpa android.*, tanpa Robolectric). */
class UpdateVersionsTest {

    @Test fun patchBumpIsNewer() { assertTrue(UpdateVersions.isNewer("0.9.8", "0.9.9")) }

    @Test fun sameVersionIsNotNewer() { assertFalse(UpdateVersions.isNewer("0.9.9", "0.9.9")) }

    @Test fun olderVersionIsNotNewer() { assertFalse(UpdateVersions.isNewer("0.9.9", "0.9.8")) }

    @Test fun doubleDigitPatchComparesNumerically() {
        assertTrue(UpdateVersions.isNewer("0.9.9", "0.9.10"))
    }

    @Test fun minorBumpIsNewer() { assertTrue(UpdateVersions.isNewer("0.9.9", "0.10.0")) }

    @Test fun majorBumpIsNewer() { assertTrue(UpdateVersions.isNewer("0.9.9", "1.0.0")) }

    @Test fun vPrefixIsIgnored() { assertTrue(UpdateVersions.isNewer("0.9.8", "v0.9.9")) }

    @Test fun suffixAfterDigitsIsIgnored() {
        assertEquals(listOf(0, 9, 9), UpdateVersions.parseVersion("0.9.9-beta"))
    }

    @Test fun missingSegmentsTreatedAsZero() {
        assertTrue(UpdateVersions.isNewer("0.9.9", "1"))
        assertFalse(UpdateVersions.isNewer("1", "0.9.9"))
    }

    @Test fun formatMbUsesIndonesianDecimal() {
        assertEquals("45,8", UpdateVersions.formatMb(48029696L))
        assertEquals("0", UpdateVersions.formatMb(0L))
    }
}
