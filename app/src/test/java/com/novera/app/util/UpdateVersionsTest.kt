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

    // ===== v0.9.10: catatan rilis di dialog update =====

    @Test fun sanitizeNotesEmptyInputReturnsEmpty() {
        assertEquals("", UpdateVersions.sanitizeNotes(""))
        assertEquals("", UpdateVersions.sanitizeNotes("   \n\n  "))
    }

    @Test fun sanitizeNotesStripsMarkdown() {
        val md = "## Fitur Baru\n\n- **Deteksi otomatis.** Buka [repo](https://github.com/x)\n\n* perbaikan `ApkInstaller`\n\n3. Langkah ketiga"
        val out = UpdateVersions.sanitizeNotes(md)
        assertFalse(out.contains("#"))
        assertFalse(out.contains("**"))
        assertFalse(out.contains("`"))
        assertFalse(out.contains("](http"))
        assertTrue(out.contains("• "))
        assertTrue(out.contains("Deteksi otomatis."))
        assertTrue(out.contains("perbaikan ApkInstaller"))
        assertTrue(out.contains("3. Langkah ketiga"))
    }

    @Test fun sanitizeNotesRemovesHtmlTagsAndRunsTogether() {
        val out = UpdateVersions.sanitizeNotes("<img src=\"x.png\">Judul</a>\n\n\n\nBaris berikut")
        assertFalse(out.contains("<"))
        assertFalse(out.contains(">"))
        assertTrue(out.contains("Judul"))
        assertFalse(out.contains("\n\n\n"))
    }

    @Test fun sanitizeNotesTruncatesLongText() {
        val out = UpdateVersions.sanitizeNotes("abc".repeat(1000))
        assertTrue(out.length <= UpdateVersions.NOTES_MAX_CHARS + 1)
        assertTrue(out.endsWith("…"))
    }
}
