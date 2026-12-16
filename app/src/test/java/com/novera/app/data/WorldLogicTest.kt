package com.novera.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tes JVM untuk bug data P0-03/P0-04 (roster per Volume & fallback Beranda). */
class WorldLogicTest {

    @Test fun rosterOf_filtersByRequestedVolume() {
        val world = World()
        val v1 = world.rosterOf("v1")
        assertEquals(4, v1.size)
        assertTrue(v1.all { it.volId == "v1" })
        assertTrue(world.rosterOf("v2").isEmpty())
        assertTrue(world.rosterOf("tidak-ada").isEmpty())
    }

    @Test fun rosterOf_neverLeaksCharacterFromAnotherVolume() {
        val world = World()
        world.volChars.add(VolumeChar("v2", "k5", "Pendukung", null))
        val v1Ids = world.rosterOf("v1").map { it.chId }.toSet()
        val v2Ids = world.rosterOf("v2").map { it.chId }.toSet()
        assertEquals(setOf("k1", "k2", "k3", "k4"), v1Ids)
        assertEquals(setOf("k5"), v2Ids)
    }

    @Test fun continueChapter_usesSeriesOwnChapter() {
        val world = World()
        val chapter = world.continueChapter("s1")
        assertEquals("c1", chapter?.id)
    }

    @Test fun continueChapter_returnsNullInsteadOfThrowingWhenSeriesHasNoBab() {
        val world = World()
        world.chapters.removeAll { it.kind == ChKind.BAB }
        assertNull(world.continueChapter("s1"))
    }

    @Test fun continueChapter_doesNotFallBackToAnotherSeries() {
        val world = World()
        // Series tanpa dokumen sama sekali.
        world.series.add(Series("s2", "Series Kosong", emptyList(), emptyList(), "",
            "ide", "Indonesia", "1 Jan 2026", "1 Jan 2026", mutableListOf(), 0))
        assertNull(world.continueChapter("s2"))
    }
}
