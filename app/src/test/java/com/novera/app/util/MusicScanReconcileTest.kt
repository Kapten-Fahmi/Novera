package com.novera.app.util

import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tes rekonsiliasi pindai (M3): penanda "file tidak ditemukan" tanpa menghapus data pengguna. */
class MusicScanReconcileTest {

    @Test
    fun computeMissingIsDifferenceOfStableKeys() {
        val previous = setOf("media:1", "media:2", "media:3")
        val current = setOf("media:2", "media:3", "media:4")

        assertEquals(setOf("media:1"), MusicAvailability.computeMissing(previous, current))
    }

    @Test
    fun reconcileMarksOnlyVanishedKeys() {
        MusicAvailability.clear()
        MusicAvailability.reconcile(
            previous = setOf("media:10", "media:11", "net:audius:abc"),
            current = setOf("media:11", "net:audius:abc")
        )
        assertTrue(MusicAvailability.isMissing("media:10"))
        assertFalse(MusicAvailability.isMissing("media:11"))
        assertEquals(1, MusicAvailability.missingCount())
    }

    @Test
    fun libraryTrackKeyMatchesRoomTrackKeyFormat() {
        val track = MusicTrack("ms42", "Lag", "mar1", null, "mf1", 120, "Ambient", 1)
        assertEquals("media:42", MusicAccess.trackKeyOf(track))
    }

    @org.junit.Before
    fun resetLibrary() {
        MusicMockData.loadDemoData()
    }

    @org.junit.After
    fun restoreLibrary() {
        // Koleksi MusicMockData dipakai bersama; kembalikan data demo agar tes lain tidak terpengaruh.
        MusicMockData.loadDemoData()
    }

    @Test
    fun downloadedTrackIsAddedOnceWithContentUri() {
        MusicMockData.tracks.clear()
        MusicMockData.artists.clear()
        MusicMockData.albums.clear()
        MusicMockData.folders.clear()

        val uri = "content://media/external/audio/media/777"
        val first = MusicLibraryIndex.addDownloaded(uri, "Trek Baru", "Artis", "Album", 180)
        assertNotNull(first)
        assertEquals(uri, first!!.contentUri)
        assertEquals("ms777", first.id)
        assertEquals(1, MusicMockData.tracks.size)

        // Rescan/unduh ulang dengan URI sama tidak menduplikasi.
        val second = MusicLibraryIndex.addDownloaded(uri, "Trek Baru", "Artis", "Album", 180)
        assertNotNull(second)
        assertEquals(1, MusicMockData.tracks.size)
        assertEquals("media:777", MusicAccess.trackKeyOf(second!!))
    }

    @Test
    fun mediaIdParsedFromContentUriOnly() {
        assertEquals("123", MusicLibraryIndex.mediaIdFromUri("content://media/external/audio/media/123"))
        assertNull(MusicLibraryIndex.mediaIdFromUri("/storage/emulated/0/Music/a.mp3"))
        assertNull(MusicLibraryIndex.mediaIdFromUri(null))
    }

    @Test
    fun downloadFileNameIsSanitized() {
        assertEquals("AC_DC - Back.In.Black", MusicDownloads.sanitizeFileName("AC/DC - Back.In.Black"))
        assertEquals("a_b_c", MusicDownloads.sanitizeFileName("a\\b:c"))
        assertEquals("Novera", MusicDownloads.sanitizeFileName("   "))
        assertTrue(MusicDownloads.sanitizeFileName("x".repeat(300)).length <= 120)
    }
}
