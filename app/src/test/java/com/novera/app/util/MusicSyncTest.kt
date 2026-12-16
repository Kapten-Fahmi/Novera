package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes logika sinkronisasi lagu aktif ↔ state UI ([MusicSyncLogic]).
 *
 * Skenario utama: lagu berpindah dari LUAR UI (tombol Next/Previous di notifikasi media,
 * lock screen, atau headset Bluetooth) — indeks antrean, posisi, dan status putar harus
 * ikut berpindah, dan UI diberi tahu lewat `trackChanged`.
 */
class MusicSyncTest {

    private val queueIds = listOf("ms1", "ms2", "ms3", "ms4")

    @Test
    fun externalTransitionMovesIndexAndResetsPosition() {
        val r = MusicSyncLogic.resolve(
            queueIds = queueIds,
            currentIndex = 0,
            activeMediaId = "ms3",
            sessionIsPlaying = false,
            playWhenReady = true
        )
        assertEquals(2, r.index)
        assertEquals(0, r.positionSec)
        assertTrue(r.trackChanged)
        assertTrue(r.playing)
    }

    @Test
    fun transitionBackwardsAlsoSyncs() {
        val r = MusicSyncLogic.resolve(queueIds, 3, "ms1", sessionIsPlaying = true, playWhenReady = true)
        assertEquals(0, r.index)
        assertEquals(0, r.positionSec)
        assertTrue(r.trackChanged)
    }

    @Test
    fun sameTrackKeepsPositionAndReportsNoChange() {
        val r = MusicSyncLogic.resolve(queueIds, 1, "ms2", sessionIsPlaying = true, playWhenReady = true)
        assertEquals(1, r.index)
        assertNull(r.positionSec)
        assertFalse(r.trackChanged)
        assertTrue(r.playing)
    }

    @Test
    fun unknownMediaIdKeepsCurrentIndex() {
        val r = MusicSyncLogic.resolve(queueIds, 2, "net:99", sessionIsPlaying = false, playWhenReady = false)
        assertEquals(2, r.index)
        assertNull(r.positionSec)
        assertFalse(r.trackChanged)
        assertFalse(r.playing)
    }

    @Test
    fun nullMediaIdKeepsCurrentIndex() {
        val r = MusicSyncLogic.resolve(queueIds, 2, null, sessionIsPlaying = false, playWhenReady = false)
        assertEquals(2, r.index)
        assertFalse(r.trackChanged)
    }

    @Test
    fun pausedSessionReportsNotPlaying() {
        val r = MusicSyncLogic.resolve(queueIds, 0, "ms1", sessionIsPlaying = false, playWhenReady = false)
        assertFalse(r.playing)
        assertFalse(r.trackChanged)
    }

    @Test
    fun activeIndexMatchesStableTrackKeys() {
        assertEquals(2, MusicSyncLogic.activeIndex(queueIds, "ms3"))
        assertEquals(-1, MusicSyncLogic.activeIndex(queueIds, " "))
        assertEquals(-1, MusicSyncLogic.activeIndex(queueIds, null))
        assertEquals(-1, MusicSyncLogic.activeIndex(queueIds, "MS3"))
    }
}
