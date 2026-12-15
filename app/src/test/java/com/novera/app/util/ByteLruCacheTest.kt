package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tes anggaran byte cache artwork (M5) — pengganti batas "jumlah item". */
class ByteLruCacheTest {

    private fun cache(max: Int) = ByteLruCache<String, String>(max) { it.length }

    @Test
    fun evictsLeastRecentlyUsedWhenBudgetExceeded() {
        val c = cache(10)
        c.put("a", "aaaa")   // 4
        c.put("b", "bbbb")   // 8
        assertEquals("aaaa", c.get("a"))  // a jadi paling baru dipakai
        c.put("c", "cccc")   // 12 > 10 → buang yang paling lama: b
        assertNull(c.get("b"))
        assertEquals("aaaa", c.get("a"))
        assertEquals("cccc", c.get("c"))
        assertTrue(c.sizeBytes() <= 10)
    }

    @Test
    fun valueLargerThanBudgetIsNotCached() {
        val c = cache(4)
        assertNull(c.put("big", "123456789"))
        assertNull(c.get("big"))
        assertEquals(0, c.sizeBytes())
    }

    @Test
    fun replacingKeyAdjustsByteCount() {
        val c = cache(20)
        c.put("k", "1234")
        c.put("k", "123456")
        assertEquals(6, c.sizeBytes())
        assertEquals(1, c.size())
    }

    @Test
    fun trimToFractionKeepsBudgetSmall() {
        val c = cache(100)
        repeat(10) { c.put("k$it", "x".repeat(10)) }
        assertEquals(100, c.sizeBytes())
        c.trimTo(0.25f)
        assertTrue("sisa ≤ 25%", c.sizeBytes() <= 25)
        assertTrue(c.size() >= 1)
    }

    @Test
    fun clearResetsEverything() {
        val c = cache(10)
        c.put("a", "aaaa")
        c.clear()
        assertEquals(0, c.sizeBytes())
        assertEquals(0, c.size())
    }
}
