package com.novera.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.novera.app.data.db.entity.MusicFavoriteEntity
import com.novera.app.data.db.entity.MusicPlaylistEntity
import com.novera.app.data.db.entity.MusicPlaylistTrackEntity
import com.novera.app.data.db.entity.MusicQueueItemEntity
import com.novera.app.data.db.entity.MusicQueueStateEntity
import com.novera.app.data.db.entity.MusicRecentEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MusicDao {

    // -------------------------------------------------------------- Playlist
    @Query("SELECT * FROM music_playlist ORDER BY sortOrder ASC, updatedAt DESC")
    abstract fun observePlaylists(): Flow<List<MusicPlaylistEntity>>

    @Query("SELECT * FROM music_playlist WHERE id = :id")
    abstract fun observePlaylist(id: String): Flow<MusicPlaylistEntity?>

    @Query("SELECT * FROM music_playlist WHERE id = :id")
    abstract suspend fun getPlaylist(id: String): MusicPlaylistEntity?

    @Query("SELECT * FROM music_playlist_track WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    abstract fun observePlaylistTracks(playlistId: String): Flow<List<MusicPlaylistTrackEntity>>

    @Query("SELECT * FROM music_playlist_track WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    abstract suspend fun getPlaylistTracks(playlistId: String): List<MusicPlaylistTrackEntity>

    @Upsert
    abstract suspend fun upsertPlaylist(playlist: MusicPlaylistEntity)

    @Query("DELETE FROM music_playlist WHERE id = :id")
    abstract suspend fun deletePlaylist(id: String)

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM music_playlist_track WHERE playlistId = :playlistId")
    abstract suspend fun maxTrackSort(playlistId: String): Int

    @Upsert
    abstract suspend fun upsertPlaylistTrack(track: MusicPlaylistTrackEntity)

    @Query("DELETE FROM music_playlist_track WHERE playlistId = :playlistId AND trackKey = :trackKey")
    abstract suspend fun deletePlaylistTrack(playlistId: String, trackKey: String)

    @Query("DELETE FROM music_playlist_track WHERE playlistId = :playlistId")
    abstract suspend fun deletePlaylistTracks(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertPlaylistTracks(tracks: List<MusicPlaylistTrackEntity>)

    /** Ganti isi playlist dalam satu transaksi; tidak meninggalkan urutan setengah jadi. */
    @Transaction
    open suspend fun replacePlaylistTracks(playlistId: String, tracks: List<MusicPlaylistTrackEntity>) {
        deletePlaylistTracks(playlistId)
        insertPlaylistTracks(tracks)
    }

    // -------------------------------------------------------------- Favorit
    @Query("SELECT * FROM music_favorite ORDER BY addedAt DESC")
    abstract fun observeFavorites(): Flow<List<MusicFavoriteEntity>>

    @Query("SELECT * FROM music_favorite WHERE trackKey = :trackKey")
    abstract suspend fun getFavorite(trackKey: String): MusicFavoriteEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM music_favorite WHERE trackKey = :trackKey)")
    abstract suspend fun isFavorite(trackKey: String): Boolean

    @Upsert
    abstract suspend fun upsertFavorite(favorite: MusicFavoriteEntity)

    @Query("DELETE FROM music_favorite WHERE trackKey = :trackKey")
    abstract suspend fun deleteFavorite(trackKey: String)

    // --------------------------------------------------------------- Recent
    @Query("SELECT * FROM music_recent ORDER BY playedAt DESC LIMIT :limit")
    abstract fun observeRecent(limit: Int): Flow<List<MusicRecentEntity>>

    @Query("SELECT * FROM music_recent WHERE trackKey = :trackKey")
    abstract suspend fun getRecent(trackKey: String): MusicRecentEntity?

    @Query("SELECT * FROM music_recent ORDER BY playedAt DESC LIMIT :limit")
    abstract suspend fun getRecentNow(limit: Int): List<MusicRecentEntity>

    @Upsert
    abstract suspend fun upsertRecent(recent: MusicRecentEntity)

    @Query("DELETE FROM music_recent WHERE trackKey = :trackKey")
    abstract suspend fun deleteRecent(trackKey: String)

    // ---------------------------------------------------------------- Queue
    @Query("SELECT * FROM music_queue_state WHERE id = 1")
    abstract fun observeQueueState(): Flow<MusicQueueStateEntity?>

    @Query("SELECT * FROM music_queue_state WHERE id = 1")
    abstract suspend fun getQueueState(): MusicQueueStateEntity?

    @Query("SELECT * FROM music_queue_item ORDER BY position ASC")
    abstract fun observeQueueItems(): Flow<List<MusicQueueItemEntity>>

    @Query("SELECT * FROM music_queue_item ORDER BY position ASC")
    abstract suspend fun getQueueItems(): List<MusicQueueItemEntity>

    @Upsert
    abstract suspend fun upsertQueueState(state: MusicQueueStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertQueueItems(items: List<MusicQueueItemEntity>)

    @Query("DELETE FROM music_queue_item")
    abstract suspend fun deleteQueueItems()

    @Query("DELETE FROM music_queue_state")
    abstract suspend fun deleteQueueState()

    /** Simpan snapshot antrean secara atomik. */
    @Transaction
    open suspend fun replaceQueue(state: MusicQueueStateEntity, items: List<MusicQueueItemEntity>) {
        upsertQueueState(state)
        deleteQueueItems()
        insertQueueItems(items)
    }

    @Transaction
    open suspend fun clearQueue() {
        deleteQueueItems()
        deleteQueueState()
    }
}
