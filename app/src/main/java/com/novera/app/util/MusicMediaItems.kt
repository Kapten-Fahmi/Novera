package com.novera.app.util

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.novera.app.data.MusicMockData
import com.novera.app.data.MusicTrack

/**
 * M6: konversi model lagu Novera → `MediaItem` Media3.
 *
 * Urutan sumber yang dipakai (sama dengan pemutar lama):
 * 1. `streamUrl` (lagu internet penuh/preview),
 * 2. `contentUri` (MediaStore — jalur utama lagu perangkat sejak M3),
 * 3. `path` (cadangan; hanya dipakai bila tidak ada dua di atas).
 *
 * Metadata dipakai notifikasi, lock screen, dan Android Auto/headset.
 */
object MusicMediaItems {

    fun of(track: MusicTrack): MediaItem? {
        val uri = when {
            !track.streamUrl.isNullOrBlank() -> Uri.parse(track.streamUrl)
            !track.contentUri.isNullOrBlank() -> Uri.parse(track.contentUri)
            !track.path.isNullOrBlank() -> Uri.fromFile(java.io.File(track.path))
            else -> return null
        }
        val artist = track.netArtist
            ?: MusicMockData.artist(track.artistId)?.name.orEmpty()
        val album = track.netAlbum
            ?: MusicMockData.album(track.albumId)?.name
        val meta = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(artist)
            .apply {
                if (!album.isNullOrBlank()) setAlbumTitle(album)
                if (track.netArtUrl != null) setArtworkUri(Uri.parse(track.netArtUrl))
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(meta)
            .build()
    }

    /** Hanya lagu yang benar-benar punya sumber audio. */
    fun of(tracks: List<MusicTrack>): List<MediaItem> = tracks.mapNotNull { of(it) }
}
