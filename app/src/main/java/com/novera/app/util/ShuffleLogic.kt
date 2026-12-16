package com.novera.app.util

import kotlin.random.Random

/**
 * Logika urutan acak Music (murni, tanpa Android) — diuji unit secara deterministik.
 *
 * - [fisherYates] membuat satu permutasi acak lengkap (Fisher-Yates) dari `size` indeks.
 * - [next] memilih indeks berikutnya dari permutasi: tidak pernah mengulang lagu yang sama
 *   berturut-turut bila antrean > 1, dan tidak mengulang sebelum semua lagu dimainkan.
 * - [prev] memakai riwayat (`history`) agar tombol Previous kembali persis ke lagu sebelumnya.
 */
object ShuffleLogic {

    /** Permutasi Fisher-Yates; hasil selalu berisi 0..size-1 tepat satu kali. */
    fun fisherYates(size: Int, random: Random): List<Int> {
        if (size <= 1) return (0 until size.coerceAtLeast(0)).toList()
        val order = MutableList(size) { it }
        for (i in size - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = order[i]
            order[i] = order[j]
            order[j] = tmp
        }
        return order
    }

    /**
     * Indeks berikutnya untuk mode shuffle.
     *
     * @param order permutasi dari [fisherYates]
     * @param position posisi sekarang di dalam [order] (-1 = belum mulai)
     * @param current indeks lagu sekarang di antrean
     * @param wrap true bila boleh mulai putaran baru (Repeat ALL / skip manual)
     * @param random dipakai hanya saat memilih awal putaran baru
     * @return indeks antrean berikutnya, atau null bila antrean habis dan wrap=false
     */
    fun next(
        order: List<Int>,
        position: Int,
        current: Int,
        wrap: Boolean,
        random: Random
    ): Pair<Int, Int>? {
        if (order.isEmpty()) return null
        if (order.size == 1) return 0 to position
        var pos = position
        var candidate: Int
        var guard = 0
        do {
            pos += 1
            if (pos >= order.size) {
                if (!wrap) return null
                pos = 0
            }
            candidate = order[pos]
            guard += 1
        } while (candidate == current && guard <= order.size)
        return candidate to pos
    }

    /**
     * Indeks sebelumnya dari riwayat. Bila riwayat kosong:
     * - wrap=true -> indeks terakhir permutasi (atau apa pun selain `current`),
     * - wrap=false -> null (tidak berpindah).
     */
    fun prev(history: List<Int>, order: List<Int>, current: Int, wrap: Boolean): Int? {
        if (history.isNotEmpty()) {
            val last = history.last()
            return if (last != current) last else history.dropLast(1).lastOrNull()
        }
        if (!wrap || order.isEmpty()) return null
        return order.lastOrNull { it != current } ?: order.last()
    }
}
