package com.novera.app.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes logika timeout splash video.
 *
 * Bug yang dijaga: timer lama (2 dtk) mulai sejak Activity dibuat dan memicu fallback
 * native sebelum SurfaceTexture siap / MediaPlayer selesai menyiapkan decoder di
 * perangkat lambat seperti Realme C15/C21.
 */
class SplashVideoTimeoutsTest {

    @Test
    fun surfaceTimeoutIsSeparateAndNotTwoSeconds() {
        assertEquals(5_000L, SplashVideoTimeouts.SURFACE_TIMEOUT_MS)
        assertEquals(8_000L, SplashVideoTimeouts.FIRST_FRAME_TIMEOUT_MS)
        assertTrue(SplashVideoTimeouts.SURFACE_TIMEOUT_MS < SplashVideoTimeouts.FIRST_FRAME_TIMEOUT_MS)
    }

    @Test
    fun surfaceWaitDoesNotTimeOutAtOldTwoSecondLimit() {
        val t = SplashVideoTimeouts()
        t.startSurfaceWait(0L)

        assertFalse("2 dtk belum boleh timeout", t.isTimedOut(2_000L))
        assertFalse("4.999 dtk belum boleh timeout", t.isTimedOut(4_999L))
        assertTrue("5 dtk: surface timeout", t.isTimedOut(5_000L))
    }

    @Test
    fun surfaceAvailableCancelsSurfaceDeadline() {
        val t = SplashVideoTimeouts()
        t.startSurfaceWait(0L)
        assertTrue(t.onSurfaceAvailable())
        assertEquals(SplashVideoTimeouts.Stage.PREPARING, t.stage)

        // Meski prepareAsync belum dipanggil, timeout surface tidak boleh memicu fallback.
        assertFalse(t.isTimedOut(100_000L))
    }

    @Test
    fun duplicateSurfaceCallbackIsIgnored() {
        val t = SplashVideoTimeouts()
        t.startSurfaceWait(0L)
        assertTrue(t.onSurfaceAvailable())
        assertFalse("callback surface ganda harus ditolak", t.onSurfaceAvailable())
    }

    @Test
    fun firstFrameTimeoutStartsAfterPrepareAsyncNotAtActivityStart() {
        val t = SplashVideoTimeouts()
        t.startSurfaceWait(0L)
        assertTrue(t.onSurfaceAvailable())

        // Surface siap di 4 dtk, prepareAsync dijalankan di 5 dtk.
        val scheduled = t.startFirstFrameWait(5_000L)
        assertEquals(8_000L, scheduled)
        assertEquals(SplashVideoTimeouts.Stage.WAITING_FIRST_FRAME, t.stage)

        // 2 dtk sejak Activity mulai (5 dtk – 3 dtk) belum timeout.
        assertFalse(t.isTimedOut(7_999L))
        // 8 dtk sejak prepareAsync, bukan sejak Activity mulai.
        assertFalse(t.isTimedOut(12_999L))
        assertTrue(t.isTimedOut(13_000L))
    }

    @Test
    fun firstFrameTimeoutIsNotArmedBeforeSurfaceAndPrepare() {
        val t = SplashVideoTimeouts()
        assertEquals(0L, t.startFirstFrameWait(0L))
        assertFalse(t.isTimedOut(100_000L))

        t.startSurfaceWait(0L)
        assertEquals("prepareAsync sebelum surface tidak sah", 0L, t.startFirstFrameWait(1_000L))
        // Yang aktif tetap timeout surface (5 dtk), bukan timeout frame pertama (8 dtk).
        assertFalse(t.isTimedOut(4_999L))
        assertTrue(t.isTimedOut(5_000L))
        assertEquals(SplashVideoTimeouts.Stage.WAITING_SURFACE, t.stage)
    }

    @Test
    fun firstFrameCancelsTimeoutSoVideoIsNotStopped() {
        val t = SplashVideoTimeouts()
        t.startSurfaceWait(0L)
        assertTrue(t.onSurfaceAvailable())
        t.startFirstFrameWait(5_000L)

        t.onFirstFrame()
        assertTrue(t.isSettled)
        assertEquals(SplashVideoTimeouts.Stage.SETTLED, t.stage)
        assertFalse("setelah frame pertama tidak boleh ada timeout", t.isTimedOut(Long.MAX_VALUE))
        assertEquals(0L, t.remainingMs(5_000L))
    }

    @Test
    fun failureOrSkipCancelsBothTimeouts() {
        val t = SplashVideoTimeouts()
        t.startSurfaceWait(0L)
        t.settle()
        assertTrue(t.isSettled)
        assertFalse(t.isTimedOut(100_000L))
        assertEquals("settle tidak boleh mengaktifkan timer baru", 0L, t.startSurfaceWait(100_000L))
        assertFalse(t.isTimedOut(200_000L))
    }

    @Test
    fun surfaceTimeoutStillWorksWhenSurfaceNeverArrives() {
        val t = SplashVideoTimeouts()
        t.startSurfaceWait(1_000L)

        assertFalse(t.isTimedOut(2_000L))
        assertEquals(SplashVideoTimeouts.Stage.WAITING_SURFACE, t.stage)
        assertTrue(t.isTimedOut(6_000L))
    }
}
