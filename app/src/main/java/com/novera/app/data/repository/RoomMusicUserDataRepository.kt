package com.novera.app.data.repository

import com.novera.app.data.db.Ids
import com.novera.app.data.db.NoveraDatabase
import com.novera.app.data.db.entity.MusicFavoriteEntity
import com.novera.app.data.db.entity.MusicPlaylistEntity
import com.novera.app.data.db.entity.MusicPlaylistTrackEntity
import com.novera.app.data.db.entity.MusicQueueItemEntity
import com.novera.app.data.db.entity.MusicQueueStateEntity
import com.novera.app.data.db.entity.MusicRecentEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext

/** Implementasi Room untuk playlist, favorit, recent, dan snapshot antrean Music. */
class RoomMusicUserDataRepository(
    db: NoveraDatabase,
    private val io: CoroutineDispatcher = Dispatchers.IO
) : MusicUserDataRepository {

    private val dao = db.musicDao()

    override val playlists: Flow<List<MusicPlaylistEntity>> = dao.observePlaylists()

    override fun observePlaylistTracks(playlistId: String): Flow<List<MusicPlaylistTrackEntity>> =
        dao.observePlaylistTracks(playlistId)

    override suspend fun createPlaylist(name: String, description: String): MusicPlaylistEntity =
        withContext(io) {
            require(name.isNotBlank()) { "Nama playlist tidak boleh kosong" }
            val timestamp = System.currentTimeMillis()
            val entity = MusicPlaylistEntity(
                id = Ids.newId(),
                name = name.trim(),
                description = description,
                createdAt = timestamp,
                updatedAt = timestamp
            )
            dao.upsertPlaylist(entity)
            entity
        }

    override suspend fun importPlaylist(
        id: String, name: String, description: String, trackKeys: List<String>
    ) = withContext(io) {
        val timestamp = System.currentTimeMillis()
        dao.upsertPlaylist(
            MusicPlaylistEntity(
                id = id, name = name.trim(), description = description,
                createdAt = timestamp, updatedAt = timestamp
            )
        )
        val clean = trackKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        dao.replacePlaylistTracks(
            id,
            clean.mapIndexed { index, key ->
                MusicPlaylistTrackEntity(id, key, index, timestamp)
            }
        )
    }

    override suspend fun updatePlaylist(playlist: MusicPlaylistEntity) = withContext(io) {
        dao.upsertPlaylist(playlist.copy(updatedAt = System.currentTimeMillis()))
    }

    override suspend fun deletePlaylist(playlistId: String) = withContext(io) {
        dao.deletePlaylist(playlistId)
    }

    override suspend fun addTrack(playlistId: String, trackKey: String) = withContext(io) {
        require(trackKey.isNotBlank()) { "Track key tidak boleh kosong" }
        requireNotNull(dao.getPlaylist(playlistId)) { "Playlist tidak ditemukan" }
        val nextSort = dao.maxTrackSort(playlistId) + 1
        dao.upsertPlaylistTrack(
            MusicPlaylistTrackEntity(
                playlistId = playlistId,
                trackKey = trackKey,
                sortOrder = nextSort,
                addedAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun removeTrack(playlistId: String, trackKey: String) = withContext(io) {
        dao.deletePlaylistTrack(playlistId, trackKey)
    }

    override suspend fun replacePlaylistTracks(playlistId: String, trackKeys: List<String>) =
        withContext(io) {
            requireNotNull(dao.getPlaylist(playlistId)) { "Playlist tidak ditemukan" }
            val clean = trackKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val timestamp = System.currentTimeMillis()
            val entities = clean.mapIndexed { index, key ->
                MusicPlaylistTrackEntity(
                    playlistId = playlistId,
                    trackKey = key,
                    sortOrder = index,
                    addedAt = timestamp
                )
            }
            dao.replacePlaylistTracks(playlistId, entities)
        }

    override val favorites: Flow<List<MusicFavoriteEntity>> = dao.observeFavorites()

    override suspend fun setFavorite(track: MusicTrackSnapshot, favorite: Boolean) = withContext(io) {
        require(track.trackKey.isNotBlank()) { "Track key tidak boleh kosong" }
        if (favorite) {
            dao.upsertFavorite(
                MusicFavoriteEntity(
                    trackKey = track.trackKey,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    durationSec = track.durationSec,
                    artworkUrl = track.artworkUrl,
                    source = track.source,
                    addedAt = System.currentTimeMillis()
                )
            )
        } else {
            dao.deleteFavorite(track.trackKey)
        }
    }

    override suspend fun isFavorite(trackKey: String): Boolean = withContext(io) {
        dao.isFavorite(trackKey)
    }

    override fun observeRecent(limit: Int): Flow<List<MusicRecentEntity>> =
        dao.observeRecent(limit.coerceIn(1, 200))

    override suspend fun recordRecent(track: MusicTrackSnapshot, playedAt: Long) = withContext(io) {
        require(track.trackKey.isNotBlank()) { "Track key tidak boleh kosong" }
        val previous = dao.getRecent(track.trackKey)
        dao.upsertRecent(
            MusicRecentEntity(
                trackKey = track.trackKey,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationSec = track.durationSec,
                artworkUrl = track.artworkUrl,
                source = track.source,
                playedAt = playedAt,
                playCount = (previous?.playCount ?: 0) + 1
            )
        )
    }

    override fun observeQueue(): Flow<MusicQueueSnapshot?> =
        combine(dao.observeQueueState(), dao.observeQueueItems()) { state, queueItems ->
            state?.let {
                MusicQueueSnapshot(
                    currentIndex = it.currentIndex,
                    positionMs = it.positionMs,
                    shuffle = it.shuffle,
                    repeatMode = it.repeatMode,
                    updatedAt = it.updatedAt,
                    items = queueItems
                )
            }
        }

    override suspend fun saveQueue(snapshot: MusicQueueSnapshot) = withContext(io) {
        val timestamp = System.currentTimeMillis()
        val maxIndex = (snapshot.items.size - 1).coerceAtLeast(0)
        val state = MusicQueueStateEntity(
            id = 1,
            currentIndex = snapshot.currentIndex.coerceIn(0, maxIndex),
            positionMs = snapshot.positionMs.coerceAtLeast(0L),
            shuffle = snapshot.shuffle,
            repeatMode = snapshot.repeatMode.coerceIn(0, 2),
            updatedAt = timestamp
        )
        val items = snapshot.items.mapIndexed { index, item ->
            item.copy(position = index)
        }
        dao.replaceQueue(state, items)
    }

    override suspend fun clearQueue() = withContext(io) {
        dao.clearQueue()
    }
}
