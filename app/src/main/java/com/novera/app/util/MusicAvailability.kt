package com.novera.app.util

/**
 * Penanda lagu yang hilang dari perangkat (reconciliation M3).
 *
 * Alasan tidak menghapus baris: file audio bisa hilang sementara (SD card dilepas,
 * izin dicabut, file dipindah). Playlist/favorit/riwayat milik pengguna tetap utuh;
 * UI cukup menandai "File tidak ditemukan" dan pengguna memutuskan sendiri.
 */
object MusicAvailability {

    private val missing = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun missingKeys(): Set<String> = missing.toSet()

    fun isMissing(trackKey: String): Boolean = missing.contains(trackKey)

    /** Tandai satu kunci hilang (mis. playlist memuat track yang tidak ada di perangkat). */
    fun markMissing(trackKey: String) {
        if (trackKey.isNotBlank()) missing.add(trackKey)
    }

    /** Penanda untuk lagu (kunci stabil `media:<id>`). */
    fun isMissing(track: com.novera.app.data.MusicTrack): Boolean =
        isMissing(com.novera.app.util.MusicAccess.trackKeyOf(track))

    fun missingCount(): Int = missing.size

    /** Murni: kunci yang hilang = sebelumnya - sekarang. */
    fun computeMissing(previous: Set<String>, current: Set<String>): Set<String> =
        previous - current

    /** Simpan hasil rekonsiliasi terakhir (dipanggil setelah pindai sukses). */
    fun reconcile(previous: Set<String>, current: Set<String>) {
        missing.clear()
        missing.addAll(computeMissing(previous, current))
    }

    fun clear() = missing.clear()
}
