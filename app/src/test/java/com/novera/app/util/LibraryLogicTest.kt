package com.novera.app.util

import com.novera.app.data.Series
import com.novera.app.util.LibraryLogic.UiState
import org.junit.Assert.assertEquals
import org.junit.Test

/** Regresi crash Library: keputusan keadaan UI & filter/sort adalah logika murni yang kini diuji. */
class LibraryLogicTest {

    private fun series(id: String, title: String, genre: List<String>, created: String, updated: String) =
        Series(id, title, genre, emptyList(), "", "draft", "id", created, updated, mutableListOf(), 0)

    private val a = series("a", "bintang Jatuh", listOf("Fantasi", "Petualangan"), "2026-01-03", "2026-12-01")
    private val b = series("b", "Cahaya Utara", listOf("Sci-Fi"), "2026-01-01", "2026-12-09")
    private val c = series("c", "arus Waktu", listOf("Fantasi"), "2026-01-02", "2026-11-20")
    private val all = listOf(a, b, c)

    @Test
    fun uiState_priority() {
        assertEquals(UiState.ERROR, LibraryLogic.uiState(true, true, 3, 3))
        assertEquals(UiState.ERROR, LibraryLogic.uiState(true, false, 3, 3))
        assertEquals(UiState.LOADING, LibraryLogic.uiState(false, false, 3, 3))
        assertEquals(UiState.EMPTY, LibraryLogic.uiState(false, true, 0, 0))
        assertEquals(UiState.FILTER_EMPTY, LibraryLogic.uiState(false, true, 3, 0))
        assertEquals(UiState.CONTENT, LibraryLogic.uiState(false, true, 3, 2))
    }

    @Test
    fun genres_startWithAll_uniqueInOrder() {
        assertEquals(listOf("Semua", "Fantasi", "Petualangan", "Sci-Fi"), LibraryLogic.genres(all))
        assertEquals(listOf("Semua"), LibraryLogic.genres(emptyList()))
    }

    @Test
    fun filter_byGenre() {
        assertEquals(listOf(a, b, c), LibraryLogic.filterAndSort(all, "Semua", 0))
        assertEquals(listOf(a, c), LibraryLogic.filterAndSort(all, "Fantasi", 0))
        assertEquals(emptyList<Series>(), LibraryLogic.filterAndSort(all, "Horor", 0))
    }

    @Test
    fun sort_options() {
        assertEquals(listOf(a, b, c), LibraryLogic.filterAndSort(all, "Semua", 0))   // urutan asli
        assertEquals(listOf(b, a, c), LibraryLogic.filterAndSort(all, "Semua", 1))   // diperbarui terbaru dulu
        assertEquals(listOf(c, a, b), LibraryLogic.filterAndSort(all, "Semua", 2))   // judul A-Z, abaikan huruf besar/kecil
        assertEquals(listOf(b, c, a), LibraryLogic.filterAndSort(all, "Semua", 3))   // tanggal dibuat naik
    }

    @Test
    fun filterThenSort_combine() {
        assertEquals(listOf(c, a), LibraryLogic.filterAndSort(all, "Fantasi", 2))
        assertEquals(listOf(a, c), LibraryLogic.filterAndSort(all, "Fantasi", 1))
    }
}
