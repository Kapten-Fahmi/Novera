package com.novera.app.util

/**
 * Logika penyamaan state pemutar dengan `MediaController` (Media3) — murni, tanpa Android.
 *
 * Dipakai oleh [MusicPlayer.syncFromSession] ketika `ExoPlayer` berpindah lagu dari luar UI
 * (tombol Notifikasi, Lock Screen, headset Bluetooth, atau lagu habis). Dipisah supaya
 * perilakunya dapat diuji unit di JVM.
 *
 * Kunci pencocokan = `MediaItem.mediaId`, yang selalu diisi id stabil trek
 * ([com.novera.app.util.MusicMediaItems]); jadi mode Shuffle pun tidak menggeser indeks.
 */
object MusicSyncLogic {

    /** Hasil penyamaan satu siklus. */
    data class Resolution(
        /** Indeks baru di `MusicPlayer.queue` (−1 bila tidak diketahui). */
        val index: Int,
        /** Posisi baru dalam detik, atau null bila posisi lama masih sah. */
        val positionSec: Int?,
        /** Status putar gabungan `isPlaying` + `playWhenReady`. */
        val playing: Boolean,
        /** True bila lagu aktif berubah (UI perlu menyegarkan Now Playing/Mini Player). */
        val trackChanged: Boolean
    )

    /** Indeks antrean yang cocok dengan [activeMediaId]; −1 bila tidak ada. */
    fun activeIndex(queueIds: List<String>, activeMediaId: String?): Int {
        val id = activeMediaId?.trim().orEmpty()
        if (id.isEmpty()) return -1
        return queueIds.indexOfFirst { it == id }
    }

    /**
     * Hitung state tampilan dari state sesi.
     *
     * - Perpindahan lagu (termasuk dari notifikasi) → indeks baru + posisi 0.
     * - `playWhenReady` dipakai sebagai cadangan `isPlaying` selama buffering, supaya UI
     *   tidak berkedip "jeda" saat transisi lagu.
     */
    fun resolve(
        queueIds: List<String>,
        currentIndex: Int,
        activeMediaId: String?,
        sessionIsPlaying: Boolean,
        playWhenReady: Boolean
    ): Resolution {
        val found = activeIndex(queueIds, activeMediaId)
        val changed = found >= 0 && found != currentIndex
        return Resolution(
            index = if (found >= 0) found else currentIndex,
            positionSec = if (changed) 0 else null,
            playing = sessionIsPlaying || playWhenReady,
            trackChanged = changed
        )
    }
}
