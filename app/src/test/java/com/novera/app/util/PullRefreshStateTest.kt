package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes logika ambang tarik & reset pull-to-refresh ([PullRefreshState]).
 *
 * Ini logika yang sama yang dipakai `InfinityRefreshLayout`, jadi hasil tes berlaku untuk
 * gestur nyata tanpa perlu emulator.
 */
class PullRefreshStateTest {

    private val threshold = 300f

    private fun state() = PullRefreshState(threshold)

    @Test
    fun pullIsBlockedWhileRefreshing() {
        val s = state()
        s.setPull(threshold)
        assertTrue(s.release())
        assertTrue(s.refreshing)
        assertFalse("tarikan tidak boleh mulai saat memuat ulang", s.canStartPull(false))
        assertFalse("jarak tidak boleh bertambah saat memuat ulang", s.addPull(500f))
        assertEquals(0.0, s.pullDistance.toDouble(), 0.0)
    }

    @Test
    fun pullIsBlockedWhenContentCanScrollUp() {
        val s = state()
        assertFalse(s.canStartPull(childCanScrollUp = true))
        assertTrue(s.canStartPull(childCanScrollUp = false))
    }

    @Test
    fun progressGrowsWithDistanceAndClampsAtOne() {
        val s = state()
        s.setPull(threshold / 2f)
        assertEquals(0.5, s.progress.toDouble(), 0.001)
        assertTrue(s.indicatorVisible)
        s.setPull(threshold * 10f)
        assertEquals(1.0, s.progress.toDouble(), 0.001)
        assertEquals((threshold * 2f).toDouble(), s.pullDistance.toDouble(), 0.001)
        assertEquals((threshold * 2f * PullRefreshState.DAMPING).toDouble(), s.contentOffset.toDouble(), 0.001)
    }

    @Test
    fun indicatorHiddenBelowMinimumProgress() {
        val s = state()
        s.setPull(1f)
        assertFalse(s.indicatorVisible)
    }

    @Test
    fun releaseBelowThresholdResetsWithoutRefreshing() {
        val s = state()
        s.setPull(threshold * 0.5f)
        assertFalse("di bawah ambang tidak memicu muat ulang", s.release())
        assertFalse(s.refreshing)
        assertEquals(0.0, s.pullDistance.toDouble(), 0.0)
        assertTrue("tarikan berikutnya boleh dimulai", s.canStartPull(false))
    }

    @Test
    fun releaseExactlyAtTriggerRatioStartsRefresh() {
        val s = state()
        s.setPull(threshold * PullRefreshState.TRIGGER_RATIO)
        assertTrue(s.release())
        assertTrue(s.refreshing)
        assertEquals(0.0, s.pullDistance.toDouble(), 0.0)
    }

    @Test
    fun justBelowTriggerRatioDoesNotStartRefresh() {
        val s = state()
        s.setPull(threshold * PullRefreshState.TRIGGER_RATIO - 1f)
        assertFalse(s.release())
        assertFalse(s.refreshing)
    }

    @Test
    fun cancelResetsWithoutTriggering() {
        val s = state()
        s.setPull(threshold)
        s.reset()
        assertEquals(0.0, s.pullDistance.toDouble(), 0.0)
        assertFalse(s.refreshing)
    }

    @Test
    fun finishEnablesPullAgain() {
        val s = state()
        s.setPull(threshold)
        assertTrue(s.release())
        assertTrue(s.refreshing)
        s.finish()
        assertFalse(s.refreshing)
        assertTrue(s.canStartPull(false))
    }

    @Test
    fun nestedPullAccumulatesAndIgnoresUpwardScroll() {
        val s = state()
        assertTrue(s.addPull(120f))
        assertTrue(s.addPull(60f))
        assertEquals(180.0, s.pullDistance.toDouble(), 0.001)
        assertFalse("gulir naik (dy negatif) bukan tarikan", s.addPull(-90f))
        assertEquals(180.0, s.pullDistance.toDouble(), 0.001)
    }

    @Test
    fun secondReleaseWithoutPullDoesNothing() {
        val s = state()
        assertFalse(s.release())
        assertFalse(s.refreshing)
    }
}
