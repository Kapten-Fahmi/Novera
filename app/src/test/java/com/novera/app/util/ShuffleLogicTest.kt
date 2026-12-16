package com.novera.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Tes shuffle deterministik (Fisher-Yates + riwayat Previous). */
class ShuffleLogicTest {

    @Test
    fun fisherYatesIsAPermutationOfAllIndices() {
        repeat(20) { seed ->
            val order = ShuffleLogic.fisherYates(8, Random(seed))
            assertEquals(8, order.size)
            assertEquals((0 until 8).toSet(), order.toSet())
        }
    }

    @Test
    fun fisherYatesWithInjectedRandomIsDeterministic() {
        val a = ShuffleLogic.fisherYates(10, Random(42))
        val b = ShuffleLogic.fisherYates(10, Random(42))
        assertEquals(a, b)
    }

    @Test
    fun nextNeverRepeatsCurrentWhenQueueHasMoreThanOne() {
        val order = ShuffleLogic.fisherYates(5, Random(7))
        var current = order.first()
        var position = 0
        repeat(4) {
            val result = ShuffleLogic.next(order, position, current, wrap = false, random = Random(1))
            requireNotNull(result)
            assertNotEquals("lagu yang sama tidak boleh dua kali berturut-turut", current, result.first)
            current = result.first
            position = result.second
        }
    }

    @Test
    fun nextWithoutWrapReturnsNullAtEndOfOrder() {
        val order = listOf(0, 1)
        val result = ShuffleLogic.next(order, order.lastIndex, current = 1, wrap = false, random = Random(0))
        assertNull(result)
    }

    @Test
    fun nextWithWrapStartsNewRound() {
        val order = listOf(0, 1)
        val result = ShuffleLogic.next(order, order.lastIndex, current = 1, wrap = true, random = Random(0))
        requireNotNull(result)
        assertEquals(0, result.first)
        assertEquals(0, result.second)
    }

    @Test
    fun singleItemQueueStaysOnSameItem() {
        val result = ShuffleLogic.next(listOf(0), 0, current = 0, wrap = true, random = Random(0))
        requireNotNull(result)
        assertEquals(0, result.first)
    }

    @Test
    fun prevUsesHistory() {
        val order = listOf(3, 1, 4, 0, 2)
        assertEquals(4, ShuffleLogic.prev(listOf(3, 1, 4), order, current = 0, wrap = false))
    }

    @Test
    fun prevWithoutHistoryFallsBackToLastOnlyWhenWrapAllowed() {
        val order = listOf(0, 1, 2)
        assertNull(ShuffleLogic.prev(emptyList(), order, current = 0, wrap = false))
        assertEquals(2, ShuffleLogic.prev(emptyList(), order, current = 0, wrap = true))
    }

    @Test
    fun fullShuffleRoundVisitsEveryTrackOnce() {
        val size = 6
        val order = ShuffleLogic.fisherYates(size, Random(99))
        var position = 0
        val visited = mutableListOf(order[0])
        repeat(size - 1) {
            val result = ShuffleLogic.next(order, position, visited.last(), wrap = false, random = Random(0))
            requireNotNull(result)
            position = result.second
            visited += result.first
        }
        assertEquals(size, visited.distinct().size)
        assertTrue(visited.size == size)
        assertFalse(visited.groupingBy { it }.eachCount().any { it.value > 1 })
    }
}
