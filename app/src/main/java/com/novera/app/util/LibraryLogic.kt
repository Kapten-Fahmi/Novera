package com.novera.app.util

import com.novera.app.data.Series

/**
 * Logika murni layar Library (tanpa Android) agar dapat diuji unit.
 * Memisahkan KEPUTUSAN keadaan UI dari PENYAJIAN (LibraryFragment) — lihat regresi crash 'rvLibrary null'.
 */
object LibraryLogic {

    const val ALL = "Semua"

    enum class UiState { LOADING, ERROR, EMPTY, FILTER_EMPTY, CONTENT }

    /** Prioritas: gagal-muat > sedang-memuat > kosong total > kosong karena filter > konten. */
    fun uiState(failLoad: Boolean, loaded: Boolean, totalCount: Int, filteredCount: Int): UiState = when {
        failLoad -> UiState.ERROR
        !loaded -> UiState.LOADING
        totalCount == 0 -> UiState.EMPTY
        filteredCount == 0 -> UiState.FILTER_EMPTY
        else -> UiState.CONTENT
    }

    /** "Semua" + genre unik berurutan kemunculan. */
    fun genres(all: List<Series>): List<String> {
        val out = mutableListOf(ALL)
        all.forEach { s -> s.genre.forEach { g -> if (!out.contains(g)) out.add(g) } }
        return out
    }

    /** sortIdx: 0 = urutan asli ('Terakhir dibuka'), 1 = diperbarui terbaru, 2 = judul A-Z, 3 = tanggal dibuat. */
    fun filterAndSort(all: List<Series>, genre: String, sortIdx: Int): List<Series> {
        val filtered = if (genre == ALL) all else all.filter { genre in it.genre }
        return when (sortIdx) {
            1 -> filtered.sortedByDescending { it.updated }
            2 -> filtered.sortedBy { it.title.lowercase() }
            3 -> filtered.sortedBy { it.created }
            else -> filtered
        }
    }
}
