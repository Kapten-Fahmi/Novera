package com.novera.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * User-data Music yang persisten (M1 foundation).
 *
 * Track disimpan memakai `trackKey` stabil:
 * - `media:<MediaStore id>` untuk lagu lokal
 * - `net:<provider>:<id>` untuk lagu internet
 *
 * Metadata snapshot disimpan agar favorit/recent/queue tetap dapat ditampilkan
 * ketika file sedang tidak tersedia; pemutaran tetap memerlukan resolusi library (M3).
 */

@Entity(
    tableName = "music_playlist",
    indices = [Index("updatedAt")]
)
data class MusicPlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "music_playlist_track",
    primaryKeys = ["playlistId", "trackKey"],
    indices = [Index("playlistId"), Index("trackKey")],
    foreignKeys = [
        ForeignKey(
            entity = MusicPlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class MusicPlaylistTrackEntity(
    val playlistId: String,
    val trackKey: String,
    val sortOrder: Int = 0,
    val addedAt: Long = 0L
)

@Entity(
    tableName = "music_favorite",
    indices = [Index("addedAt")]
)
data class MusicFavoriteEntity(
    @PrimaryKey val trackKey: String,
    val title: String,
    val artist: String = "",
    val album: String? = null,
    val durationSec: Int = 0,
    val artworkUrl: String? = null,
    val source: String = "local",
    val addedAt: Long = 0L
)

@Entity(
    tableName = "music_recent",
    indices = [Index("playedAt")]
)
data class MusicRecentEntity(
    @PrimaryKey val trackKey: String,
    val title: String,
    val artist: String = "",
    val album: String? = null,
    val durationSec: Int = 0,
    val artworkUrl: String? = null,
    val source: String = "local",
    val playedAt: Long = 0L,
    val playCount: Int = 1
)

@Entity(tableName = "music_queue_state")
data class MusicQueueStateEntity(
    /** Selalu 1: satu snapshot antrean aktif per instalasi. */
    @PrimaryKey val id: Int = 1,
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = 0,
    val updatedAt: Long = 0L
)

@Entity(
    tableName = "music_queue_item",
    indices = [Index("trackKey")]
)
data class MusicQueueItemEntity(
    @PrimaryKey val position: Int,
    val trackKey: String,
    val title: String,
    val artist: String = "",
    val album: String? = null,
    val durationSec: Int = 0,
    val artworkUrl: String? = null,
    val source: String = "local",
    val streamUrl: String? = null
)
