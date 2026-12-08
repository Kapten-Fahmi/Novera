package com.novera.app.util

import com.novera.app.data.ChKind
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Smoke test Milestone 0: memastikan jalur unit-test Gradle/CI hidup dan helper murni
 * (tanpa Android runtime) tetap benar. Test database/editor ditambahkan pada milestone berikutnya.
 */
class ExtTest {

    @Test
    fun statusLabel_knownAndUnknown() {
        assertEquals("Revisi", Ext.statusLabel("revisi"))
        assertEquals("Sedang ditulis", Ext.statusLabel("ditulis"))
        assertEquals("tak-dikenal", Ext.statusLabel("tak-dikenal"))
    }

    @Test
    fun initials_takesFirstTwoWords() {
        assertEquals("AW", Ext.initials("Arka Wibisana"))
        assertEquals("L", Ext.initials("  lira "))
        assertEquals("AB", Ext.initials("Ayu Bintang Cahya"))
    }

    @Test
    fun chapterLabel_formatsKinds() {
        assertEquals("Bab 03", chapterLabel(3, ChKind.BAB))
        assertEquals("Bab 12", chapterLabel(12, ChKind.BAB))
        assertEquals("Prolog", chapterLabel(null, ChKind.PROLOG))
        assertEquals("Epilog", chapterLabel(null, ChKind.EPILOG))
    }
}
