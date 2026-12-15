package com.novera.app.data.repository

import com.novera.app.data.db.entity.MusicFavoriteEntity
import com.novera.app.data.db.entity.MusicPlaylistEntity
import com.novera.app.data.db.entity.MusicPlaylistTrackEntity
import com.novera.app.data.db.entity.MusicQueueItemEntity
import com.novera.app.data.db.entity.MusicRecentEntity
import kotlinx.coroutines.flow.Flow

/**
 * Kunci track Music yang stabil dan independen dari ID demo `mt*`.
 * Dibuat sebelum repository dipakai agar playlist/favorit tidak rusak saat library dipindai ulang.
 */
object MusicTrackKeys {
    fun media(mediaStoreId: String): String = "media:$mediaStoreId"
    fun net(provider: String, remoteId: String): String = "net:${provider.lowercase()}:$remoteId"
}

/** Metadata minimum untuk menampilkan favorit/recent/queue tanpa membuka file. */
data class MusicTrackSnapshot(
    val trackKey: String,
    val title: String,
    val artist: String = "",
    val album: String? = null,
    val durationSec: Int = 0,
    val artworkUrl: String? = null,
    val source: String = "local",
    val streamUrl: String? = null
)

/** Snapshot antrean yang dapat dipulihkan setelah proses mati. */
data class MusicQueueSnapshot(
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val updatedAt: Long = 0L,
    val items: List<MusicQueueItemEntity> = emptyList()
)

interface MusicUserDataRepository {
    val playlists: Flow<List<MusicPlaylistEntity>>
    fun observePlaylistTracks(playlistId: String): Flow<List<MusicPlaylistTrackEntity>>

    suspend fun createPlaylist(name: String, description: String = ""): MusicPlaylistEntity

    /** Impor playlist dengan ID yang ditentukan (migrasi satu kali dari cache tampilan). */
    suspend fun importPlaylist(
        id: String,
        name: String,
        description: String = "",
        trackKeys: List<String> = emptyList()
    )
    suspend fun updatePlaylist(playlist: MusicPlaylistEntity)
    suspend fun deletePlaylist(playlistId: String)
    suspend fun addTrack(playlistId: String, trackKey: String)
    suspend fun removeTrack(playlistId: String, trackKey: String)
    suspend fun replacePlaylistTracks(playlistId: String, trackKeys: List<String>)

    val favorites: Flow<List<MusicFavoriteEntity>>
    suspend fun setFavorite(track: MusicTrackSnapshot, favorite: Boolean)
    suspend fun isFavorite(trackKey: String): Boolean

    fun observeRecent(limit: Int): Flow<List<MusicRecentEntity>>
    suspend fun recordRecent(track: MusicTrackSnapshot, playedAt: Long = System.currentTimeMillis())

    fun observeQueue(): Flow<MusicQueueSnapshot?>
    suspend fun saveQueue(snapshot: MusicQueueSnapshot)
    suspend fun clearQueue()
}
