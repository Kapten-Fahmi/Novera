package com.novera.app.util

import com.novera.app.data.MusicAlbum
import com.novera.app.data.MusicArtist
import com.novera.app.data.MusicFlags
import com.novera.app.data.MusicFolder
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicPlaylist
import com.novera.app.data.MusicTrack

/**
 * Logika murni layar Music (tanpa Android) agar dapat diuji unit (MusicLogicTest di CI).
 * Pola mengikuti util/LibraryLogic.kt: keputusan keadaan UI dipisah dari penyajian.
 */
object MusicLogic {

    const val FILTER_ALL = 0
    const val FILTER_FAVORITE = 1
    const val FILTER_NEW = 2

    // Urutan sort: Nama, Artis, Album, Durasi, Terakhir ditambahkan, Terakhir diputar
    const val SORT_NAME = 0
    const val SORT_ARTIST = 1
    const val SORT_ALBUM = 2
    const val SORT_DURATION = 3
    const val SORT_ADDED = 4
    const val SORT_RECENT = 5

    enum class HubState { PERMISSION_GATE, SCANNING, SCAN_FAILED, EMPTY_LIBRARY, CONTENT }

    /** "3:45" — aman untuk durasi 0. */
    fun durationLabel(sec: Int): String {
        val s = if (sec < 0) 0 else sec
        return String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60)
    }

    /** "m menit d detik" untuk timer (tanpa pecahan palsu). */
    fun timerLabel(sec: Int): String {
        val s = if (sec < 0) 0 else sec
        return if (s >= 60) "${s / 60} mnt ${s % 60} dtk" else "$s dtk"
    }

    /** mm:ss untuk countdown Now Playing / timer. */
    fun clockLabel(sec: Int): String = durationLabel(sec)

    fun applyFilter(tracks: List<MusicTrack>, filterIdx: Int): List<MusicTrack> = when (filterIdx) {
        FILTER_FAVORITE -> tracks.filter { it.favorite }
        FILTER_NEW -> {
            // "Baru" = lagu yang ditambahkan SETELAH baseline terlama (bukan sekadar
            // urutan terbaru), maksimal 5 teratas — kontrak MusicLogicTest.
            val min = tracks.minOfOrNull { it.addedOrder }
            if (min == null) emptyList()
            else tracks.filter { it.addedOrder > min }
                .sortedByDescending { it.addedOrder }.take(5)
        }
        else -> tracks
    }

    fun applySort(tracks: List<MusicTrack>, sortIdx: Int, albumName: (MusicTrack) -> String,
                  artistName: (MusicTrack) -> String, recentRank: (MusicTrack) -> Int): List<MusicTrack> =
        when (sortIdx) {
            SORT_ARTIST -> tracks.sortedBy { artistName(it).lowercase() }
            SORT_ALBUM -> tracks.sortedBy { albumName(it).lowercase() }
            SORT_DURATION -> tracks.sortedBy { it.durationSec }
            SORT_ADDED -> tracks.sortedByDescending { it.addedOrder }
            SORT_RECENT -> tracks.sortedBy { recentRank(it) }
            else -> tracks.sortedBy { it.title.lowercase() }
        }

    fun applyPreset(tracks: List<MusicTrack>, preset: String?): List<MusicTrack> =
        if (preset.isNullOrBlank() || preset == "Semua") tracks else tracks.filter { it.tag == preset }

    enum class ResultKind { TRACK, ALBUM, ARTIST, PLAYLIST, FOLDER }

    data class SearchResult(val kind: ResultKind, val id: String, val title: String, val sub: String)

    /** Pencarian sederhana pada satu sumber data (tidak sensitif kapital). */
    fun search(query: String, tracks: List<MusicTrack>, albums: List<MusicAlbum>,
               artists: List<MusicArtist>, playlists: List<MusicPlaylist>,
               folders: List<MusicFolder>, kindFilter: ResultKind? = null): List<SearchResult> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val out = mutableListOf<SearchResult>()
        val want = { k: ResultKind -> kindFilter == null || kindFilter == k }
        if (want(ResultKind.TRACK)) tracks.filter { it.title.lowercase().contains(q) }
            .forEach { out.add(SearchResult(ResultKind.TRACK, it.id, it.title,
                MusicMockData.artist(it.artistId)?.name ?: "")) }
        if (want(ResultKind.ALBUM)) albums.filter { it.name.lowercase().contains(q) }
            .forEach { out.add(SearchResult(ResultKind.ALBUM, it.id, it.name,
                "${MusicMockData.tracksOfAlbum(it.id).size} lagu")) }
        if (want(ResultKind.ARTIST)) artists.filter { it.name.lowercase().contains(q) }
            .forEach { out.add(SearchResult(ResultKind.ARTIST, it.id, it.name,
                "${MusicMockData.tracksOfArtist(it.id).size} lagu")) }
        if (want(ResultKind.PLAYLIST)) playlists.filter { it.name.lowercase().contains(q) }
            .forEach { out.add(SearchResult(ResultKind.PLAYLIST, it.id, it.name,
                "${it.trackIds.size} lagu")) }
        if (want(ResultKind.FOLDER)) folders.filter { it.name.lowercase().contains(q) || it.path.lowercase().contains(q) }
            .forEach { out.add(SearchResult(ResultKind.FOLDER, it.id, it.name,
                "${MusicMockData.tracksOfFolder(it.id).size} lagu")) }
        return out
    }

    /** Prioritas keadaan Hub: izin > pindai > gagal pindai > kosong > konten. */
    fun hubState(permission: MusicFlags.Permission, scan: MusicFlags.Scan,
                 trackCount: Int, demoFailScan: Boolean): HubState = when {
        permission == MusicFlags.Permission.NOT_REQUESTED -> HubState.PERMISSION_GATE
        permission == MusicFlags.Permission.DENIED || permission == MusicFlags.Permission.PERMANENT -> HubState.PERMISSION_GATE
        demoFailScan -> HubState.SCAN_FAILED
        scan == MusicFlags.Scan.RUNNING -> HubState.SCANNING
        scan == MusicFlags.Scan.FAILED -> HubState.SCAN_FAILED
        trackCount == 0 -> HubState.EMPTY_LIBRARY
        else -> HubState.CONTENT
    }

    // ---------- queue (operasi murni pada daftar id) ----------
    fun queueRemove(ids: List<String>, trackId: String): List<String> = ids.filter { it != trackId }
    fun queueMoveUp(ids: List<String>, trackId: String): List<String> {
        val i = ids.indexOf(trackId)
        if (i <= 0) return ids
        val out = ids.toMutableList()
        out.removeAt(i); out.add(i - 1, trackId)
        return out
    }
    fun queueMoveDown(ids: List<String>, trackId: String): List<String> {
        val i = ids.indexOf(trackId)
        if (i < 0 || i >= ids.size - 1) return ids
        val out = ids.toMutableList()
        out.removeAt(i); out.add(i + 1, trackId)
        return out
    }

    /** Total durasi daftar track (detik) — untuk header Playlist/Album. */
    fun totalDuration(tracks: List<MusicTrack>): Int = tracks.sumOf { it.durationSec }

    /** Label jumlah lagu yang jujur: "3 lagu" / "1 lagu" / kosong bila tak diketahui. */
    fun countLabel(n: Int): String = if (n <= 0) "" else if (n == 1) "1 lagu" else "$n lagu"

    /** Label jumlah berunit lain ("3 album"). */
    fun unitCount(n: Int, unit: String): String = if (n <= 0) "" else "$n $unit"

    /** Nama file fallback → judul (tanpa ekstensi), untuk metadata hilang. */
    fun titleFromFile(fileName: String): String =
        fileName.substringBeforeLast('.').ifBlank { fileName }

    /** Pilihan durasi Sleep Timer (menit) — tetap, urut. */
    val sleepOptions = listOf(5, 10, 15, 30, 45, 60, 90)

    /** Pilihan durasi Writing Session (menit) + kustom di sheet. */
    val sessionOptions = listOf(15, 25, 45, 60)
}
