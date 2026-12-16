package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes pembaruan playlist MediaSession saat antrean UI berubah (bug: playlist di service
 * masih lagu lama sehingga sinkronisasi `mediaId` salah).
 *
 * Yang dijaga:
 * 1. Operasi yang dihasilkan seminimal mungkin (tidak mengulang `setMediaItems`).
 * 2. Hasil operasi = antrean baru persis.
 * 3. Lagu yang sedang diputar tidak pernah dihapus/dipindah oleh operasi yang dibuat.
 */
class QueueDiffTest {

    private val a = "ms1"
    private val b = "ms2"
    private val c = "ms3"
    private val d = "ms4"

    private fun assertPlan(current: List<String>, desired: List<String>): List<QueueDiff.Op> {
        val ops = QueueDiff.plan(current, desired)
        assertEquals(
            "operasi harus menghasilkan antrean baru",
            desired,
            QueueDiff.apply(current, desired, ops)
        )
        return ops
    }

    @Test
    fun sameQueueNeedsNoCommand() {
        assertTrue(QueueDiff.plan(listOf(a, b, c), listOf(a, b, c)).isEmpty())
    }

    @Test
    fun addToQueueAppendsOneItem() {
        val ops = assertPlan(listOf(a, b), listOf(a, b, c))
        assertEquals(listOf(QueueDiff.Op.Insert(2)), ops)
    }

    @Test
    fun playNextInsertsRightAfterCurrent() {
        // "Putar berikutnya" saat lagu a berjalan: c disisipkan di posisi 1.
        val ops = assertPlan(listOf(a, b, c, d), listOf(a, d, b, c))
        assertEquals(listOf(QueueDiff.Op.Move(3, 1)), ops)
    }

    @Test
    fun removeUpcomingOnlyDeletesThatItem() {
        val ops = assertPlan(listOf(a, b, c), listOf(a, c))
        assertEquals(listOf(QueueDiff.Op.Remove(1)), ops)
    }

    @Test
    fun clearUpcomingKeepsOnlyCurrentTrack() {
        val ops = assertPlan(listOf(a, b, c, d), listOf(b))
        assertEquals(listOf(QueueDiff.Op.Remove(3), QueueDiff.Op.Remove(2), QueueDiff.Op.Remove(0)), ops)
    }

    @Test
    fun moveQueueSwapsNeighbours() {
        val ops = assertPlan(listOf(a, b, c), listOf(a, c, b))
        assertEquals(listOf(QueueDiff.Op.Move(2, 1)), ops)
    }

    @Test
    fun replaceWholeQueueWithoutDroppingActiveTrack() {
        // Hapus semua sisanya, sisipkan dua lagu baru di belakang lagu aktif.
        val ops = assertPlan(listOf(a, b), listOf(a, c, d))
        assertEquals(
            listOf(QueueDiff.Op.Remove(1), QueueDiff.Op.Insert(1), QueueDiff.Op.Insert(2)),
            ops
        )
    }

    @Test
    fun activeTrackIsNeverRemovedOrMoved() {
        val current = listOf(a, b, c, d)
        val desired = listOf(a, d, b, c) // lagu aktif a tetap di posisi 0
        assertTrue(QueueDiff.keepsActive(desired, a))
        assertTrue(QueueDiff.keepsActive(desired, b)) // b bergeser posisi, tetap lagu yang sama
        assertFalse(QueueDiff.keepsActive(listOf(a, c), b)) // b dihapus dari target → tidak aman
    }

    @Test
    fun activeIndexFollowsStableMediaIdAfterReorder() {
        // Playlist sesi lama: a,b,c. Antrean UI baru: b,a,c → lagu aktif b pindah ke 0.
        val desired = listOf(b, a, c)
        val ops = assertPlan(listOf(a, b, c), desired)
        assertEquals(0, desired.indexOf(b))
        assertEquals(listOf(QueueDiff.Op.Move(1, 0)), ops)
    }

    @Test
    fun removingEverythingAfterCurrentKeepsCurrentPlaying() {
        val ops = assertPlan(listOf(a, b), listOf(a))
        assertEquals(listOf(QueueDiff.Op.Remove(1)), ops)
        assertTrue(QueueDiff.keepsActive(listOf(a), a))
    }

    @Test
    fun emptyPlaylistIsFilledInOrder() {
        val ops = assertPlan(emptyList(), listOf(a, b))
        assertEquals(listOf(QueueDiff.Op.Insert(0), QueueDiff.Op.Insert(1)), ops)
    }
}
