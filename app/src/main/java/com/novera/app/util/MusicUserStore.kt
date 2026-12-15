package com.novera.app.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicPlaylist
import com.novera.app.data.MusicTrack
import com.novera.app.data.db.Ids
import com.novera.app.data.db.NoveraDatabase
import com.novera.app.data.db.entity.MusicPlaylistEntity
import com.novera.app.data.repository.MusicTrackKeys
import com.novera.app.data.repository.MusicTrackSnapshot
import com.novera.app.data.repository.MusicUserDataRepository
import com.novera.app.data.repository.RoomMusicUserDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Jembatan data pengguna Music ↔ Room (M5).
 *
 * Sebelumnya playlist/favorit/riwayat hanya hidup di `MusicMockData` (hilang saat proses
 * mati). Sekarang:
 * - [bind] memuat playlist, favorit, dan riwayat dari tabel Room M1 ke cache tampilan;
 * - setiap perubahan (buat/ubah/hapus playlist, tambah/keluarkan lagu, favorit, riwayat)
 *   langsung mengubah cache (UI tetap instan) dan ditulis ke Room di thread IO;
 * - satu kali migrasi: bila Room belum punya playlist, playlist yang sedang tampil
 *   (data demo) disalin ke Room supaya tidak hilang, bukan di-seed ulang setiap start.
 *
 * Kunci lagu memakai identitas stabil [MusicAccess.trackKeyOf] (`media:<id>`), sehingga
 * rescan MediaStore tidak memutus playlist/favorit/riwayat.
 */
object MusicUserStore {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())
    private var repo: MusicUserDataRepository? = null

    @Volatile
    var ready: Boolean = false
        private set

    /** Pesan jujur untuk UI bila penulisan Room gagal (bukan disembunyikan). */
    @Volatile
    var lastWriteError: String? = null
        private set

    fun keyOf(track: MusicTrack): String = MusicAccess.trackKeyOf(track)

    fun trackOfKey(key: String): MusicTrack? = MusicMockData.tracks.firstOrNull { keyOf(it) == key }

    fun bind(context: Context) {
        if (repo != null) return
        val r = RoomMusicUserDataRepository(NoveraDatabase.get(context.applicationContext))
        repo = r
        scope.launch { load(r) }
    }

    private suspend fun load(r: MusicUserDataRepository) {
        runCatching {
            var rows = r.playlists.first()
            if (rows.isEmpty() && MusicMockData.playlists.isNotEmpty()) {
                // Migrasi sekali dari data yang sedang tampil (bukan seed berulang).
                MusicMockData.playlists.toList().forEach { pl ->
                    r.importPlaylist(
                        id = if (pl.id.isBlank()) Ids.newId() else pl.id,
                        name = pl.name,
                        description = pl.desc,
                        trackKeys = pl.trackIds.mapNotNull { id -> MusicMockData.track(id)?.let(::keyOf) }
                    )
                }
                rows = r.playlists.first()
            }
            val loaded = ArrayList<MusicPlaylist>(rows.size)
            for (e in rows) {
                val keys = r.observePlaylistTracks(e.id).first()
                    .sortedBy { it.sortOrder }
                    .map { it.trackKey }
                val ids = ArrayList<String>(keys.size)
                for (k in keys) {
                    val t = trackOfKey(k)
                    if (t != null) ids.add(t.id) else MusicAvailability.markMissing(k)
                }
                loaded.add(MusicPlaylist(e.id, e.name, e.description, labelOf(e.updatedAt), ids))
            }
            val favKeys = r.favorites.first().map { it.trackKey }.toSet()
            val recentKeys = r.observeRecent(50).first().map { it.trackKey }
            main.post {
                MusicMockData.playlists.clear()
                MusicMockData.playlists.addAll(loaded)
                MusicMockData.tracks.forEach { t ->
                    t.favorite = favKeys.contains(keyOf(t))
                    if (MusicAvailability.isMissing(keyOf(t))) Unit
                }
                MusicMockData.recentOrder.clear()
                MusicMockData.recentOrder.addAll(
                    recentKeys.mapNotNull { k -> trackOfKey(k)?.id ?: run { MusicAvailability.markMissing(k); null } })
                ready = true
            }
        }.onFailure { lastWriteError = it.message }
    }

    // ---------------------------------------------------------------- playlist

    fun createPlaylist(name: String, description: String, updatedLabel: String): MusicPlaylist {
        val id = Ids.newId()
        val pl = MusicPlaylist(id, name, description, updatedLabel, mutableListOf())
        MusicMockData.playlists.add(pl)
        write { r -> r.importPlaylist(id, name, description, emptyList()) }
        return pl
    }

    fun updatePlaylist(pl: MusicPlaylist) {
        write { r ->
            r.updatePlaylist(
                MusicPlaylistEntity(
                    id = pl.id, name = pl.name, description = pl.desc,
                    createdAt = 0L, updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun deletePlaylist(id: String) {
        MusicMockData.playlists.removeAll { it.id == id }
        write { r -> r.deletePlaylist(id) }
    }

    fun addTracks(playlistId: String, tracks: List<MusicTrack>) {
        val pl = MusicMockData.playlist(playlistId) ?: return
        tracks.forEach { t -> if (!pl.trackIds.contains(t.id)) pl.trackIds.add(t.id) }
        val keys = tracks.map(::keyOf)
        write { r -> keys.forEach { r.addTrack(playlistId, it) } }
    }

    fun removeTrack(playlistId: String, trackId: String) {
        val pl = MusicMockData.playlist(playlistId) ?: return
        pl.trackIds.remove(trackId)
        val key = MusicMockData.track(trackId)?.let(::keyOf) ?: trackId
        write { r -> r.removeTrack(playlistId, key) }
    }

    // ------------------------------------------------------- favorit & riwayat

    fun setFavorite(track: MusicTrack, favorite: Boolean) {
        track.favorite = favorite
        val snap = snapshot(track)
        write { r -> r.setFavorite(snap, favorite) }
    }

    fun recordRecent(track: MusicTrack) {
        if (track.id.startsWith("mnet")) return // lagu internet tidak masuk riwayat lokal
        val rec = MusicMockData.recentOrder
        rec.remove(track.id)
        rec.add(0, track.id)
        if (rec.size > 8) rec.subList(8, rec.size).clear()
        val snap = snapshot(track)
        write { r -> r.recordRecent(snap) }
    }

    fun snapshot(track: MusicTrack): MusicTrackSnapshot = MusicTrackSnapshot(
        trackKey = keyOf(track),
        title = track.title,
        artist = MusicMockData.artist(track.artistId)?.name ?: "",
        album = MusicMockData.album(track.albumId)?.name,
        durationSec = track.durationSec,
        artworkUrl = track.netArtUrl,
        source = if (track.netProvider != null) track.netProvider.lowercase() else "local",
        streamUrl = track.streamUrl
    )

    /** Kunci playlist yang tidak punya lagu lokal (ditandai hilang, tidak dihapus). */
    fun missingKeysIn(playlistId: String): List<String> {
        val pl = MusicMockData.playlist(playlistId) ?: return emptyList()
        return pl.trackIds.filter { MusicAvailability.isMissing(it) }
    }

    fun mediaKey(id: String): String = MusicTrackKeys.media(id.removePrefix("ms").removePrefix("mt"))

    private fun labelOf(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("d MMM yyyy", Locale("id", "ID")).format(Date(millis))
    }

    private fun write(block: suspend (MusicUserDataRepository) -> Unit) {
        val r = repo ?: return
        scope.launch {
            runCatching { block(r) }
                .onSuccess { lastWriteError = null }
                .onFailure { lastWriteError = it.message }
        }
    }
}
